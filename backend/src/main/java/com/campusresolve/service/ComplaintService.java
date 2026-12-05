package com.campusresolve.service;

import com.campusresolve.dto.common.PageResponse;
import com.campusresolve.dto.complaint.*;
import com.campusresolve.dto.user.StaffLookupDto;
import com.campusresolve.entity.*;
import com.campusresolve.entity.enums.*;
import com.campusresolve.exception.ApiException;
import com.campusresolve.repository.*;
import com.campusresolve.security.UserPrincipal;
import com.campusresolve.service.ComplaintRoutingService.RoutingDecision;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.Year;
import java.util.*;

import static com.campusresolve.service.AuditService.kv;

/**
 * Complaint lifecycle and visibility rules.
 *
 * Visibility (enforced on every read and write; violations answer 404 so ticket existence never leaks):
 *  STUDENT - own complaints only.
 *  FACULTY - non-confidential complaints currently assigned to them.
 *  HOD     - non-confidential complaints of their department, except ones naming them as accused.
 *  ADMIN   - everything; verified identity on CRITICAL / confidential tickets (audited).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ComplaintService {

    private static final Set<ComplaintStatus> STAFF_SETTABLE =
            EnumSet.of(ComplaintStatus.UNDER_REVIEW, ComplaintStatus.IN_PROGRESS, ComplaintStatus.RESOLVED, ComplaintStatus.REJECTED);
    private static final Set<ComplaintStatus> AUTO_ESCALATION_EXCLUDED =
            EnumSet.of(ComplaintStatus.RESOLVED, ComplaintStatus.REJECTED, ComplaintStatus.ESCALATED);
    private static final int MAX_REOPENS = 3;
    private static final int MAX_EVIDENCE = 10;
    private static final String TICKET_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final ComplaintRepository complaintRepository;
    private final ComplaintCategoryRepository categoryRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final AssignmentRepository assignmentRepository;
    private final ComplaintHistoryRepository historyRepository;
    private final EvidenceRepository evidenceRepository;
    private final FeedbackRepository feedbackRepository;
    private final EscalationRepository escalationRepository;
    private final ComplaintRoutingService routingService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final SecureRandom random = new SecureRandom();

    @Value("${app.upload.evidence-dir}")
    private String evidenceDir;

    @Value("${app.upload.evidence-allowed-types}")
    private String evidenceAllowedTypes;

    @Value("${app.sla.critical-hours:24}")
    private int criticalHours;

    public record EvidenceFile(Resource resource, String fileName, String contentType, long size) {
    }

    // =================================================================== create
    @Transactional
    public ComplaintDetailDto create(CreateComplaintRequest req, UserPrincipal me) {
        User student = userRepository.findById(me.getId())
                .orElseThrow(() -> ApiException.notFound("User not found"));
        ComplaintCategory category = categoryRepository.findById(req.categoryId())
                .filter(ComplaintCategory::isActive)
                .orElseThrow(() -> ApiException.badRequest("Please choose a valid category"));
        Department dept = req.departmentId() != null
                ? departmentRepository.findById(req.departmentId()).filter(Department::isActive)
                    .orElseThrow(() -> ApiException.badRequest("Please choose a valid department"))
                : student.getDepartment();

        User accused = null;
        if (req.accusedUserId() != null) {
            accused = userRepository.findById(req.accusedUserId())
                    .orElseThrow(() -> ApiException.badRequest("The named person was not found"));
            if (accused.getId().equals(student.getId())) {
                throw ApiException.badRequest("You cannot name yourself as the accused");
            }
        }

        RoutingDecision d = routingService.route(category, dept, req.title(), req.description(), accused, student);

        Complaint c = complaintRepository.save(Complaint.builder()
                .ticketNo(nextTicketNo())
                .title(req.title().trim())
                .description(req.description().trim())
                .category(category)
                .department(dept)
                .student(student)
                .anonymous(req.anonymous())
                .confidential(d.confidential())
                .priority(d.priority())
                .routedToRole(d.target())
                .accusedUser(accused)
                .accusedDescription(blankToNull(req.accusedDescription()))
                .incidentDate(req.incidentDate())
                .incidentLocation(blankToNull(req.incidentLocation()))
                .dueDate(d.dueDate())
                .status(ComplaintStatus.SUBMITTED)
                .build());

        addHistory(c, student, null, ComplaintStatus.SUBMITTED, "Complaint submitted", false);
        addHistory(c, null, null, null, "Routing: " + d.reason() + " -> " + d.target() + ", SLA " + d.slaHours() + "h", true);

        if (d.assignee() != null) {
            assignInternal(c, d.assignee(), null, "Auto-routed: " + d.reason(), true);
        }

        if (c.isConfidential()) {
            for (User admin : userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.ADMIN)) {
                if (d.assignee() != null && admin.getId().equals(d.assignee().getId())) continue;
                notificationService.notify(admin, c, NotificationType.ESCALATED,
                        "CRITICAL complaint " + c.getTicketNo(),
                        "A " + category.getName() + " complaint needs action within " + d.slaHours() + " hours.");
            }
        }
        notificationService.notify(student, c, NotificationType.STATUS_CHANGE,
                "Complaint " + c.getTicketNo() + " submitted",
                "Your complaint has been received" + (c.isConfidential()
                        ? " and sent directly to the Higher Authority."
                        : ". Expected resolution by " + c.getDueDate() + "."));

        auditService.log("COMPLAINT_CREATE", "COMPLAINT", c.getId(), kv(
                "ticketNo", c.getTicketNo(), "category", category.getName(), "priority", c.getPriority(),
                "routedTo", c.getRoutedToRole(), "confidential", c.isConfidential(), "anonymous", c.isAnonymous()));
        return toDetail(c, me);
    }

    // =================================================================== reads
    @Transactional(readOnly = true)
    public PageResponse<ComplaintSummaryDto> myComplaints(UserPrincipal me, int page, int size) {
        return PageResponse.of(complaintRepository.findByStudent_IdOrderByCreatedAtDesc(me.getId(), pageable(page, size)),
                this::toSummary);
    }

    /** scope = open | closed | all (ignored when status is given). */
    @Transactional(readOnly = true)
    public PageResponse<ComplaintSummaryDto> queue(UserPrincipal me, String scope, ComplaintStatus status,
                                                   Long departmentId, Boolean confidential, int page, int size) {
        Collection<ComplaintStatus> statuses;
        if (status != null) {
            statuses = EnumSet.of(status);
        } else if ("closed".equalsIgnoreCase(scope)) {
            statuses = ComplaintStatus.CLOSED;
        } else if ("all".equalsIgnoreCase(scope)) {
            statuses = EnumSet.allOf(ComplaintStatus.class);
        } else {
            statuses = EnumSet.complementOf(EnumSet.copyOf(ComplaintStatus.CLOSED));
        }
        Pageable p = pageable(page, size);
        return switch (me.getRole()) {
            case FACULTY -> PageResponse.of(complaintRepository.facultyQueue(me.getId(), statuses, p), this::toSummary);
            case HOD -> {
                if (me.getDepartmentId() == null) throw ApiException.forbidden("Your account has no department");
                yield PageResponse.of(complaintRepository.departmentQueueForViewer(me.getDepartmentId(), me.getId(), statuses, p),
                        this::toSummary);
            }
            case ADMIN -> PageResponse.of(complaintRepository.adminQueue(confidential, departmentId, statuses, p), this::toSummary);
            default -> throw ApiException.forbidden("Students use 'My Complaints'");
        };
    }

    @Transactional
    public ComplaintDetailDto detail(Long id, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        if (me.getRole() == Role.ADMIN && c.isConfidential()) {
            auditService.log("VIEW_CONFIDENTIAL_IDENTITY", "COMPLAINT", c.getId(),
                    kv("ticketNo", c.getTicketNo(), "anonymous", c.isAnonymous()));
        }
        return toDetail(c, me);
    }

    /** Staff an HOD / ADMIN may assign this complaint to (never the accused or the complainant). */
    @Transactional(readOnly = true)
    public List<StaffLookupDto> assignableStaff(Long id, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        requireRole(me, Role.HOD, Role.ADMIN);
        List<User> pool = new ArrayList<>();
        if (c.isConfidential()) {
            pool.addAll(userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.ADMIN));
        } else {
            if (c.getDepartment() != null) {
                pool.addAll(userRepository.findByRoleInAndDepartment_IdAndActiveTrueOrderByFullNameAsc(
                        List.of(Role.FACULTY, Role.HOD), c.getDepartment().getId()));
            }
            if (me.getRole() == Role.ADMIN) {
                pool.addAll(userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.ADMIN));
            }
        }
        Long accusedId = c.getAccusedUser() != null ? c.getAccusedUser().getId() : null;
        Long studentId = c.getStudent().getId();
        return pool.stream()
                .filter(u -> !u.getId().equals(accusedId) && !u.getId().equals(studentId))
                .map(StaffLookupDto::from)
                .toList();
    }

    // =================================================================== staff actions
    @Transactional
    public ComplaintDetailDto updateStatus(Long id, StatusUpdateRequest req, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        requireRole(me, Role.FACULTY, Role.HOD, Role.ADMIN);
        ComplaintStatus target = req.status();
        if (!STAFF_SETTABLE.contains(target)) {
            throw ApiException.badRequest("Status " + target + " cannot be set directly");
        }
        if (c.getStatus().isClosed()) {
            throw ApiException.badRequest("This complaint is closed. The student must reopen it before it can change.");
        }
        if (target == c.getStatus()) {
            throw ApiException.badRequest("Complaint is already " + target);
        }
        String remark = blankToNull(req.remark());
        Instant now = Instant.now();
        String publicText;
        if (target == ComplaintStatus.REJECTED) {
            String reason = blankToNull(req.rejectionReason());
            if (reason == null) {
                throw ApiException.badRequest("A rejection reason is required when rejecting a complaint");
            }
            c.setRejectionReason(reason);
            c.setClosedAt(now);
            publicText = "Rejected: " + reason;
        } else if (target == ComplaintStatus.RESOLVED) {
            c.setResolvedAt(now);
            c.setClosedAt(now);
            if (remark != null && !req.internal()) c.setResolutionRemarks(remark);
            publicText = "Marked as resolved" + (remark != null && !req.internal() ? ": " + remark : "");
        } else {
            publicText = "Status changed to " + target.name().replace('_', ' ')
                    + (remark != null && !req.internal() ? ": " + remark : "");
        }
        ComplaintStatus old = c.getStatus();
        c.setStatus(target);
        User actor = userRepository.getReferenceById(me.getId());
        addHistory(c, actor, old, target, publicText, false);
        if (remark != null && req.internal()) {
            addHistory(c, actor, null, null, remark, true);
        }
        notificationService.notify(c.getStudent(), c, NotificationType.STATUS_CHANGE,
                c.getTicketNo() + " is now " + target.name().replace('_', ' '), publicText);
        auditService.log("STATUS_CHANGE", "COMPLAINT", c.getId(), kv("from", old, "to", target));
        return toDetail(c, me);
    }

    @Transactional
    public ComplaintDetailDto assign(Long id, AssignRequest req, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        requireRole(me, Role.HOD, Role.ADMIN);
        if (c.getStatus().isClosed()) throw ApiException.badRequest("Closed complaints cannot be reassigned");

        User a = userRepository.findById(req.assigneeId()).filter(User::isActive)
                .orElseThrow(() -> ApiException.badRequest("Assignee not found or inactive"));
        if (c.getAccusedUser() != null && a.getId().equals(c.getAccusedUser().getId())) {
            throw ApiException.badRequest("A complaint can never be assigned to the accused person");
        }
        if (a.getId().equals(c.getStudent().getId())) {
            throw ApiException.badRequest("A complaint cannot be assigned to the complainant");
        }
        if (c.getCurrentAssignee() != null && a.getId().equals(c.getCurrentAssignee().getId())) {
            throw ApiException.badRequest("Already assigned to " + a.getFullName());
        }
        if (c.isConfidential()) {
            if (a.getRole() != Role.ADMIN) {
                throw ApiException.badRequest("CRITICAL / confidential complaints can only be handled by the Higher Authority");
            }
        } else if (a.getRole() == Role.ADMIN) {
            if (me.getRole() != Role.ADMIN) throw ApiException.badRequest("Use Escalate to send a complaint to the Higher Authority");
        } else {
            if (a.getRole() != Role.FACULTY && a.getRole() != Role.HOD) {
                throw ApiException.badRequest("Complaints can only be assigned to faculty or HOD");
            }
            Long deptId = c.getDepartment() != null ? c.getDepartment().getId() : null;
            if (a.getDepartment() == null || !a.getDepartment().getId().equals(deptId)) {
                throw ApiException.badRequest("Assignee must belong to the complaint's department");
            }
        }
        c.setRoutedToRole(switch (a.getRole()) {
            case FACULTY -> RoutingTarget.FACULTY;
            case HOD -> RoutingTarget.HOD;
            default -> RoutingTarget.ADMIN;
        });
        assignInternal(c, a, userRepository.getReferenceById(me.getId()), blankToNull(req.note()), true);
        auditService.log("ASSIGN", "COMPLAINT", c.getId(), kv("assigneeId", a.getId(), "assignee", a.getFullName()));
        return toDetail(c, me);
    }

    @Transactional
    public ComplaintDetailDto escalate(Long id, EscalateRequest req, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        requireRole(me, Role.FACULTY, Role.HOD);
        if (c.getStatus().isClosed()) throw ApiException.badRequest("Closed complaints cannot be escalated");
        RoutingTarget to = me.getRole() == Role.FACULTY ? RoutingTarget.HOD : RoutingTarget.ADMIN;
        escalateInternal(c, to, userRepository.getReferenceById(me.getId()), EscalationTrigger.MANUAL, req.reason().trim());
        auditService.log("ESCALATE", "COMPLAINT", c.getId(), kv("to", c.getRoutedToRole(), "reason", req.reason()));
        // After escalating, the caller may no longer be the handler; return the view only if still visible.
        return canView(c, me) ? toDetail(c, me) : null;
    }

    @Transactional
    public ComplaintDetailDto addRemark(Long id, RemarkRequest req, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        requireRole(me, Role.FACULTY, Role.HOD, Role.ADMIN);
        addHistory(c, userRepository.getReferenceById(me.getId()), null, null, req.remark().trim(), req.internal());
        if (!req.internal()) {
            notificationService.notify(c.getStudent(), c, NotificationType.STATUS_CHANGE,
                    "New update on " + c.getTicketNo(), req.remark().trim());
        }
        return toDetail(c, me);
    }

    // =================================================================== student actions
    @Transactional
    public ComplaintDetailDto reopen(Long id, ReopenRequest req, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        requireRole(me, Role.STUDENT);
        if (!c.getStatus().isClosed()) throw ApiException.badRequest("Only resolved or rejected complaints can be reopened");
        if (c.getReopenCount() >= MAX_REOPENS) {
            throw ApiException.badRequest("This complaint has been reopened " + MAX_REOPENS + " times. Please file a new complaint.");
        }
        ComplaintStatus old = c.getStatus();
        int hours = c.getPriority() == Priority.CRITICAL ? criticalHours : c.getCategory().getSlaHours();
        c.setStatus(ComplaintStatus.REOPENED);
        c.setReopenCount(c.getReopenCount() + 1);
        c.setResolvedAt(null);
        c.setClosedAt(null);
        c.setRejectionReason(null);
        c.setDueDate(Instant.now().plus(Duration.ofHours(hours)));
        addHistory(c, userRepository.getReferenceById(me.getId()), old, ComplaintStatus.REOPENED,
                "Reopened: " + req.reason().trim(), false);
        if (c.getCurrentAssignee() != null) {
            notificationService.notify(c.getCurrentAssignee(), c, NotificationType.STATUS_CHANGE,
                    c.getTicketNo() + " was reopened", req.reason().trim());
        }
        auditService.log("COMPLAINT_REOPEN", "COMPLAINT", c.getId(), kv("reopenCount", c.getReopenCount()));
        return toDetail(c, me);
    }

    @Transactional
    public FeedbackDto submitFeedback(Long id, FeedbackRequest req, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        requireRole(me, Role.STUDENT);
        if (!c.getStatus().isClosed()) throw ApiException.badRequest("Feedback can be given once the complaint is resolved or rejected");
        if (feedbackRepository.existsByComplaint_Id(c.getId())) throw ApiException.conflict("Feedback already submitted");
        Feedback f = feedbackRepository.save(Feedback.builder()
                .complaint(c).student(c.getStudent()).rating(req.rating()).comments(blankToNull(req.comments())).build());
        if (c.getCurrentAssignee() != null) {
            notificationService.notify(c.getCurrentAssignee(), c, NotificationType.FEEDBACK,
                    "Feedback on " + c.getTicketNo(), "Rated " + req.rating() + "/5");
        }
        auditService.log("FEEDBACK", "COMPLAINT", c.getId(), kv("rating", req.rating()));
        return FeedbackDto.from(f);
    }

    // =================================================================== evidence
    @Transactional
    public EvidenceDto uploadEvidence(Long id, MultipartFile file, UserPrincipal me) {
        Complaint c = loadVisible(id, me);
        if (file == null || file.isEmpty()) throw ApiException.badRequest("Please choose a file");
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        Set<String> allowed = new HashSet<>();
        for (String t : evidenceAllowedTypes.split(",")) allowed.add(t.trim().toLowerCase(Locale.ROOT));
        if (!allowed.contains(type)) {
            throw ApiException.badRequest("File type not allowed. Allowed: JPG, PNG, WEBP, PDF, MP4, MP3");
        }
        if (evidenceRepository.countByComplaint_Id(c.getId()) >= MAX_EVIDENCE) {
            throw ApiException.badRequest("A complaint can have at most " + MAX_EVIDENCE + " evidence files");
        }
        String original = sanitizeFileName(file.getOriginalFilename());
        String ext = "";
        int dot = original.lastIndexOf('.');
        if (dot >= 0) {
            String e = original.substring(dot + 1).toLowerCase(Locale.ROOT);
            if (e.matches("[a-z0-9]{1,8}")) ext = "." + e;
        }
        String stored = UUID.randomUUID() + ext;
        Path dir = Paths.get(evidenceDir).toAbsolutePath().normalize();
        Path target = dir.resolve(stored).normalize();
        String sha;
        try {
            Files.createDirectories(dir);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new DigestInputStream(file.getInputStream(), md)) {
                Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            }
            sha = HexFormat.of().formatHex(md.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            log.error("Evidence upload failed", e);
            throw new ApiException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Could not store the file");
        }
        Evidence ev = evidenceRepository.save(Evidence.builder()
                .complaint(c).uploadedBy(userRepository.getReferenceById(me.getId()))
                .originalName(original).storedName(stored).contentType(type)
                .sizeBytes(file.getSize()).sha256(sha).build());
        addHistory(c, userRepository.getReferenceById(me.getId()), null, null, "Evidence uploaded: " + original, false);
        auditService.log("EVIDENCE_UPLOAD", "COMPLAINT", c.getId(), kv("file", original, "sha256", sha));
        return EvidenceDto.from(ev);
    }

    @Transactional
    public EvidenceFile downloadEvidence(Long evidenceId, UserPrincipal me) {
        Evidence ev = evidenceRepository.findById(evidenceId)
                .orElseThrow(() -> ApiException.notFound("File not found"));
        Complaint c = loadVisible(ev.getComplaint().getId(), me);
        Path path = Paths.get(evidenceDir).toAbsolutePath().normalize().resolve(ev.getStoredName()).normalize();
        if (!Files.exists(path)) throw ApiException.notFound("File is missing on the server");
        if (c.isConfidential()) {
            auditService.log("EVIDENCE_DOWNLOAD", "COMPLAINT", c.getId(), kv("evidenceId", evidenceId));
        }
        return new EvidenceFile(new FileSystemResource(path), ev.getOriginalName(), ev.getContentType(), ev.getSizeBytes());
    }

    // =================================================================== auto-escalation (scheduler)
    @Transactional(readOnly = true)
    public List<Long> overdueComplaintIds() {
        return complaintRepository.findOverdueIds(Instant.now(), AUTO_ESCALATION_EXCLUDED);
    }

    /** Escalates one overdue ticket one tier up. Returns false if it no longer qualifies. */
    @Transactional
    public boolean autoEscalate(Long id) {
        Complaint c = complaintRepository.findById(id).orElse(null);
        if (c == null || AUTO_ESCALATION_EXCLUDED.contains(c.getStatus()) || !c.getDueDate().isBefore(Instant.now())) {
            return false;
        }
        RoutingTarget to = (c.getRoutedToRole() == RoutingTarget.FACULTY && !c.isConfidential())
                ? RoutingTarget.HOD : RoutingTarget.ADMIN;
        Instant due = c.getDueDate();
        escalateInternal(c, to, null, EscalationTrigger.AUTO, "SLA breached - due " + due + " passed without resolution");
        auditService.logAs(null, "AUTO_ESCALATE", "COMPLAINT", c.getId(),
                kv("ticketNo", c.getTicketNo(), "to", c.getRoutedToRole(), "level", c.getEscalationLevel()));
        return true;
    }

    // =================================================================== internals
    private void escalateInternal(Complaint c, RoutingTarget wanted, User by, EscalationTrigger trigger, String reason) {
        User target = routingService.escalationTarget(c, wanted);
        RoutingTarget actual = target != null && target.getRole() == Role.HOD ? RoutingTarget.HOD : RoutingTarget.ADMIN;
        if (c.isConfidential()) actual = RoutingTarget.ADMIN;
        ComplaintStatus old = c.getStatus();
        int fromLevel = c.getEscalationLevel();

        escalationRepository.save(Escalation.builder()
                .complaint(c).fromLevel(fromLevel).toLevel(fromLevel + 1).fromStatus(old)
                .escalatedToRole(actual).escalatedTo(target).escalatedBy(by)
                .triggerType(trigger).reason(reason.length() > 1000 ? reason.substring(0, 1000) : reason)
                .build());

        c.setEscalationLevel(fromLevel + 1);
        c.setStatus(ComplaintStatus.ESCALATED);
        c.setRoutedToRole(actual);
        c.setDueDate(Instant.now().plus(Duration.ofHours(criticalHours)));
        addHistory(c, by, old, ComplaintStatus.ESCALATED,
                (trigger == EscalationTrigger.AUTO ? "Auto-escalated" : "Escalated") + " to "
                        + (actual == RoutingTarget.ADMIN ? "Higher Authority" : "HOD"), false);
        addHistory(c, by, null, null, "Escalation reason: " + reason, true);

        if (target != null && (c.getCurrentAssignee() == null || !target.getId().equals(c.getCurrentAssignee().getId()))) {
            assignInternal(c, target, by, "Escalation: " + reason, false);
        }
        if (target != null) {
            notificationService.notify(target, c, NotificationType.ESCALATED,
                    c.getTicketNo() + " escalated to you", reason);
        }
        notificationService.notify(c.getStudent(), c, NotificationType.ESCALATED,
                c.getTicketNo() + " escalated", "Your complaint has been escalated to "
                        + (actual == RoutingTarget.ADMIN ? "the Higher Authority" : "the HOD") + ".");
    }

    private void assignInternal(Complaint c, User assignee, User by, String note, boolean setAssignedStatus) {
        Instant now = Instant.now();
        for (Assignment a : assignmentRepository.findByComplaint_IdAndActiveTrue(c.getId())) {
            a.setActive(false);
            a.setReleasedAt(now);
        }
        assignmentRepository.save(Assignment.builder()
                .complaint(c).assignedTo(assignee).assignedBy(by).note(note).build());
        c.setCurrentAssignee(assignee);
        ComplaintStatus old = c.getStatus();
        if (setAssignedStatus && !old.isClosed() && old != ComplaintStatus.ASSIGNED) {
            c.setStatus(ComplaintStatus.ASSIGNED);
            addHistory(c, by, old, ComplaintStatus.ASSIGNED, "Assigned to a handler", false);
        }
        addHistory(c, by, null, null, "Assigned to " + assignee.getFullName() + (note != null ? " - " + note : ""), true);
        notificationService.notify(assignee, c, NotificationType.ASSIGNED,
                "Complaint " + c.getTicketNo() + " assigned to you",
                c.getPriority() + " priority, due " + c.getDueDate());
    }

    private void addHistory(Complaint c, User actor, ComplaintStatus oldS, ComplaintStatus newS, String remark, boolean internal) {
        historyRepository.save(ComplaintHistory.builder()
                .complaint(c).actor(actor).oldStatus(oldS).newStatus(newS).remark(remark).internal(internal).build());
    }

    private Complaint loadVisible(Long id, UserPrincipal me) {
        Complaint c = complaintRepository.findWithDetailsById(id)
                .orElseThrow(() -> ApiException.notFound("Complaint not found"));
        if (!canView(c, me)) throw ApiException.notFound("Complaint not found");
        return c;
    }

    private boolean canView(Complaint c, UserPrincipal me) {
        return switch (me.getRole()) {
            case STUDENT -> c.getStudent().getId().equals(me.getId());
            case FACULTY -> !c.isConfidential() && c.getCurrentAssignee() != null
                    && c.getCurrentAssignee().getId().equals(me.getId());
            case HOD -> !c.isConfidential()
                    && !(c.getAccusedUser() != null && c.getAccusedUser().getId().equals(me.getId()))
                    && ((c.getDepartment() != null && c.getDepartment().getId().equals(me.getDepartmentId()))
                        || (c.getCurrentAssignee() != null && c.getCurrentAssignee().getId().equals(me.getId())));
            case ADMIN -> true;
        };
    }

    private boolean identityVisible(Complaint c, UserPrincipal me) {
        return switch (me.getRole()) {
            case STUDENT -> c.getStudent().getId().equals(me.getId());
            case ADMIN -> !c.isAnonymous() || c.isConfidential();
            default -> !c.isAnonymous() && !c.isConfidential();
        };
    }

    private static void requireRole(UserPrincipal me, Role... roles) {
        for (Role r : roles) if (me.getRole() == r) return;
        throw ApiException.forbidden("You do not have permission to perform this action");
    }

    ComplaintSummaryDto toSummary(Complaint c) {
        User a = c.getCurrentAssignee();
        return new ComplaintSummaryDto(c.getId(), c.getTicketNo(), c.getTitle(),
                c.getCategory().getId(), c.getCategory().getName(),
                c.getDepartment() != null ? c.getDepartment().getCode() : null,
                c.getPriority(), c.getStatus(), c.getRoutedToRole(), c.isAnonymous(), c.isConfidential(),
                a != null ? a.getId() : null, a != null ? a.getFullName() : null,
                c.getDueDate(), c.isOverdue(), c.getEscalationLevel(), c.getCreatedAt(), c.getUpdatedAt());
    }

    private ComplaintDetailDto toDetail(Complaint c, UserPrincipal me) {
        boolean isStudent = me.getRole() == Role.STUDENT;
        boolean showIdentity = identityVisible(c, me);
        User s = c.getStudent();
        SubmitterDto submitter = showIdentity
                ? new SubmitterDto(s.getId(), s.getFullName(), s.getRollNo(), s.getEmail(), s.getMobileNo(),
                    s.getDepartment() != null ? s.getDepartment().getCode() : null)
                : null;

        List<ComplaintHistory> rows = isStudent
                ? historyRepository.findByComplaint_IdAndInternalFalseOrderByCreatedAtAsc(c.getId())
                : historyRepository.findByComplaint_IdOrderByCreatedAtAsc(c.getId());
        List<HistoryDto> history = rows.stream().map(h -> {
            User actor = h.getActor();
            String name;
            if (actor == null) name = "System";
            else if (actor.getId().equals(s.getId())) name = isStudent ? "You" : (showIdentity ? actor.getFullName() : "Student (anonymous)");
            else name = actor.getFullName();
            return new HistoryDto(h.getId(), name, actor != null ? actor.getRole().name() : "SYSTEM",
                    h.getOldStatus(), h.getNewStatus(), h.getRemark(), h.isInternal(), h.getCreatedAt());
        }).toList();

        List<EvidenceDto> evidence = evidenceRepository.findByComplaint_IdOrderByUploadedAtAsc(c.getId())
                .stream().map(EvidenceDto::from).toList();
        List<AssignmentDto> assignments = isStudent ? List.of()
                : assignmentRepository.findByComplaint_IdOrderByAssignedAtDesc(c.getId()).stream().map(AssignmentDto::from).toList();
        List<EscalationDto> escalations = isStudent ? List.of()
                : escalationRepository.findByComplaint_IdOrderByCreatedAtDesc(c.getId()).stream().map(EscalationDto::from).toList();
        FeedbackDto feedback = feedbackRepository.findByComplaint_Id(c.getId()).map(FeedbackDto::from).orElse(null);
        boolean owner = isStudent && s.getId().equals(me.getId());
        User a = c.getCurrentAssignee();

        return new ComplaintDetailDto(c.getId(), c.getTicketNo(), c.getTitle(), c.getDescription(),
                c.getCategory().getId(), c.getCategory().getName(),
                c.getDepartment() != null ? c.getDepartment().getId() : null,
                c.getDepartment() != null ? c.getDepartment().getCode() : null,
                c.getPriority(), c.getStatus(), c.getRoutedToRole(), c.isAnonymous(), c.isConfidential(),
                submitter,
                a != null ? a.getId() : null,
                a != null ? (isStudent && a.getRole() == Role.ADMIN ? "Higher Authority" : a.getFullName()) : null,
                c.getAccusedUser() != null ? c.getAccusedUser().getFullName() : null,
                c.getAccusedDescription(), c.getIncidentDate(), c.getIncidentLocation(),
                c.getRejectionReason(), c.getResolutionRemarks(), c.getDueDate(), c.isOverdue(),
                c.getEscalationLevel(), c.getReopenCount(), c.getResolvedAt(), c.getCreatedAt(), c.getUpdatedAt(),
                history, evidence, assignments, escalations, feedback,
                owner && c.getStatus().isClosed() && feedback == null,
                owner && c.getStatus().isClosed() && c.getReopenCount() < MAX_REOPENS);
    }

    private String nextTicketNo() {
        String prefix = "CR-" + Year.now().getValue() + "-";
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(prefix);
            for (int i = 0; i < 6; i++) sb.append(TICKET_ALPHABET.charAt(random.nextInt(TICKET_ALPHABET.length())));
            String t = sb.toString();
            if (!complaintRepository.existsByTicketNo(t)) return t;
        }
        throw new IllegalStateException("Could not allocate a ticket number");
    }

    private static Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String sanitizeFileName(String name) {
        if (name == null || name.isBlank()) return "file";
        String base = name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1);
        base = base.replaceAll("[^A-Za-z0-9._ ()-]", "_");
        return base.length() > 200 ? base.substring(base.length() - 200) : base;
    }
}
