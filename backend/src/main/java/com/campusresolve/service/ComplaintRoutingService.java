package com.campusresolve.service;

import com.campusresolve.entity.Complaint;
import com.campusresolve.entity.ComplaintCategory;
import com.campusresolve.entity.Department;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.entity.enums.RoutingTarget;
import com.campusresolve.repository.ComplaintCategoryRepository;
import com.campusresolve.repository.ComplaintRepository;
import com.campusresolve.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Decides priority, handler tier, confidentiality, SLA deadline and the initial assignee.
 *
 * Rules:
 *  - CRITICAL (category or severe keyword in title/description) => ADMIN, confidential, SLA <= 24h.
 *    Faculty and HOD never see these tickets.
 *  - HIGH => department HOD.  MEDIUM / LOW => least-loaded department faculty.
 *  - The accused user and the complainant are never chosen as assignee. If no eligible
 *    handler exists at a tier the ticket moves up (FACULTY -> HOD -> ADMIN).
 */
@Service
@RequiredArgsConstructor
public class ComplaintRoutingService {

    /** Always-on severe abuse terms, in addition to the keywords stored on CRITICAL categories. */
    private static final List<String> BUILT_IN_SEVERE = List.of(
            "ragging", "ragged", "sexual harassment", "sexually harassed", "molest", "molested",
            "assault", "assaulted", "physical abuse", "physically abused", "mental abuse", "mentally abused",
            "rape", "threatened to kill", "suicide", "self harm", "weapon");

    private final ComplaintCategoryRepository categoryRepository;
    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;

    @Value("${app.sla.critical-hours:24}")
    private int criticalHours;

    public record RoutingDecision(Priority priority,
                                  RoutingTarget target,
                                  boolean confidential,
                                  int slaHours,
                                  Instant dueDate,
                                  User assignee,
                                  String reason) {
    }

    public RoutingDecision route(ComplaintCategory category, Department dept, String title, String description,
                                 User accused, User student) {
        Priority priority = category.getDefaultPriority();
        RoutingTarget target = category.getRoutingTarget();
        boolean confidential = category.isConfidential();
        int sla = category.getSlaHours();
        String reason = "Category '" + category.getName() + "' (" + priority + ")";

        String keyword = findSevereKeyword((title == null ? "" : title) + " " + (description == null ? "" : description));
        if (priority != Priority.CRITICAL && keyword != null) {
            priority = Priority.CRITICAL;
            reason = "Severe keyword '" + keyword + "' detected - upgraded to CRITICAL";
        }
        if (priority == Priority.CRITICAL) {
            target = RoutingTarget.ADMIN;
            confidential = true;
            sla = Math.min(sla, criticalHours);
        }

        User assignee = null;
        // Walk up the tiers until an eligible handler is found.
        while (true) {
            if (target == RoutingTarget.FACULTY) {
                assignee = leastLoaded(dept == null ? List.of()
                        : userRepository.findByRoleAndDepartment_IdAndActiveTrueOrderByFullNameAsc(Role.FACULTY, dept.getId()),
                        accused, student);
                if (assignee != null) break;
                target = RoutingTarget.HOD;
                reason += "; no eligible faculty, sent to HOD";
            } else if (target == RoutingTarget.HOD) {
                assignee = leastLoaded(dept == null ? List.of()
                        : userRepository.findByRoleAndDepartment_IdAndActiveTrueOrderByFullNameAsc(Role.HOD, dept.getId()),
                        accused, student);
                if (assignee != null) break;
                target = RoutingTarget.ADMIN;
                reason += "; no eligible HOD, sent to Higher Authority";
            } else {
                assignee = leastLoaded(userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.ADMIN), accused, student);
                break;
            }
        }

        return new RoutingDecision(priority, target, confidential, sla,
                Instant.now().plus(Duration.ofHours(sla)), assignee, reason);
    }

    /**
     * Handler one tier up for an escalation: HOD of the complaint's department, else an ADMIN.
     * Confidential tickets only ever go to ADMIN.
     */
    public User escalationTarget(Complaint c, RoutingTarget wanted) {
        User accused = c.getAccusedUser();
        User student = c.getStudent();
        if (wanted == RoutingTarget.HOD && !c.isConfidential() && c.getDepartment() != null) {
            User hod = leastLoaded(userRepository.findByRoleAndDepartment_IdAndActiveTrueOrderByFullNameAsc(
                    Role.HOD, c.getDepartment().getId()), accused, student);
            if (hod != null && (c.getCurrentAssignee() == null || !hod.getId().equals(c.getCurrentAssignee().getId()))) {
                return hod;
            }
        }
        return leastLoaded(userRepository.findByRoleAndActiveTrueOrderByFullNameAsc(Role.ADMIN), accused, student);
    }

    /** First severe keyword found (whole-word, case-insensitive), or null. */
    public String findSevereKeyword(String text) {
        if (text == null || text.isBlank()) return null;
        String haystack = text.toLowerCase(Locale.ROOT);
        Set<String> keywords = new LinkedHashSet<>(BUILT_IN_SEVERE);
        for (ComplaintCategory c : categoryRepository.findAllByActiveTrueOrderByNameAsc()) {
            if (c.getDefaultPriority() == Priority.CRITICAL) {
                keywords.addAll(c.keywordList());
            }
        }
        for (String k : keywords) {
            String regex = "\\b" + Pattern.quote(k).replace(" ", "\\E\\s+\\Q") + "\\b";
            if (Pattern.compile(regex).matcher(haystack).find()) {
                return k;
            }
        }
        return null;
    }

    private User leastLoaded(List<User> candidates, User accused, User student) {
        List<User> eligible = new ArrayList<>();
        for (User u : candidates) {
            if (accused != null && Objects.equals(u.getId(), accused.getId())) continue;
            if (student != null && Objects.equals(u.getId(), student.getId())) continue;
            eligible.add(u);
        }
        return eligible.stream()
                .min(Comparator.comparingLong((User u) ->
                        complaintRepository.countByCurrentAssignee_IdAndStatusNotIn(u.getId(), ComplaintStatus.CLOSED)))
                .orElse(null);
    }
}
