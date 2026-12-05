package com.campusresolve.service;

import com.campusresolve.dto.common.LabelCountDto;
import com.campusresolve.dto.dashboard.DashboardStatsDto;
import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.repository.ComplaintMetricsRepository;
import com.campusresolve.repository.ComplaintRepository;
import com.campusresolve.repository.EscalationRepository;
import com.campusresolve.repository.FeedbackRepository;
import com.campusresolve.repository.UserRepository;
import com.campusresolve.repository.projection.LabelCount;
import com.campusresolve.repository.projection.PriorityCount;
import com.campusresolve.repository.projection.StatusCount;
import com.campusresolve.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Every number is a live COUNT / AVG against MySQL, scoped to what the viewer may see. */
@Service
@RequiredArgsConstructor
public class DashboardService {

    private final ComplaintRepository complaintRepository;
    private final ComplaintMetricsRepository metricsRepository;
    private final FeedbackRepository feedbackRepository;
    private final EscalationRepository escalationRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public DashboardStatsDto stats(UserPrincipal me) {
        Instant now = Instant.now();
        Instant weekAgo = now.minus(Duration.ofDays(7));
        return switch (me.getRole()) {
            case STUDENT -> build("STUDENT",
                    complaintRepository.countByStatusForStudent(me.getId()),
                    complaintRepository.countByPriorityForStudent(me.getId()),
                    complaintRepository.countOverdue(now, ComplaintStatus.CLOSED, null, null, me.getId()),
                    null, null, null, null, null, null, null, null);
            case FACULTY -> build("FACULTY",
                    complaintRepository.countByStatusForAssignee(me.getId()),
                    complaintRepository.countByPriorityForAssignee(me.getId()),
                    complaintRepository.countOverdue(now, ComplaintStatus.CLOSED, null, me.getId(), null),
                    null, round(feedbackRepository.averageRatingForAssignee(me.getId())),
                    null, null, null, null, null, null);
            case HOD -> {
                Long d = me.getDepartmentId();
                Map<String, Long> users = new LinkedHashMap<>();
                users.put("STUDENT", userRepository.countByRoleAndDepartment_Id(Role.STUDENT, d));
                users.put("FACULTY", userRepository.countByRoleAndDepartment_Id(Role.FACULTY, d));
                yield build("HOD",
                        complaintRepository.countByStatusForDepartment(d),
                        complaintRepository.countByPriorityForDepartment(d),
                        complaintRepository.countOverdue(now, ComplaintStatus.CLOSED, d, null, null),
                        round(metricsRepository.averageResolutionHours(d)),
                        round(feedbackRepository.averageRatingForDepartment(d)),
                        null, null, null, null, null, users);
            }
            case ADMIN -> {
                Map<String, Long> users = new LinkedHashMap<>();
                for (Role r : Role.values()) users.put(r.name(), userRepository.countByRole(r));
                yield build("ADMIN",
                        complaintRepository.countByStatusAll(),
                        complaintRepository.countByPriorityAll(),
                        complaintRepository.countOverdue(now, ComplaintStatus.CLOSED, null, null, null),
                        round(metricsRepository.averageResolutionHours(null)),
                        round(feedbackRepository.averageRating()),
                        labels(complaintRepository.countByCategoryAll()),
                        labels(complaintRepository.countByDepartmentAll()),
                        complaintRepository.countByConfidentialTrueAndStatusNotIn(ComplaintStatus.CLOSED),
                        complaintRepository.countByCreatedAtAfter(weekAgo),
                        escalationRepository.countByCreatedAtAfter(weekAgo),
                        users);
            }
        };
    }

    private DashboardStatsDto build(String scope, List<StatusCount> statusRows, List<PriorityCount> priorityRows,
                                    long overdue, Double avgHours, Double avgRating,
                                    List<LabelCountDto> byCategory, List<LabelCountDto> byDepartment,
                                    Long confidentialOpen, Long newLast7, Long escLast7, Map<String, Long> users) {
        Map<ComplaintStatus, Long> byStatus = new EnumMap<>(ComplaintStatus.class);
        for (ComplaintStatus s : ComplaintStatus.values()) byStatus.put(s, 0L);
        for (StatusCount sc : statusRows) byStatus.put(sc.getStatus(), sc.getTotal());
        Map<Priority, Long> byPriority = new EnumMap<>(Priority.class);
        for (Priority p : Priority.values()) byPriority.put(p, 0L);
        for (PriorityCount pc : priorityRows) byPriority.put(pc.getPriority(), pc.getTotal());

        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long resolved = byStatus.get(ComplaintStatus.RESOLVED);
        long rejected = byStatus.get(ComplaintStatus.REJECTED);
        return new DashboardStatsDto(scope, total, total - resolved - rejected, resolved, rejected,
                byStatus.get(ComplaintStatus.ESCALATED), overdue, byStatus, byPriority, avgHours, avgRating,
                byCategory, byDepartment, confidentialOpen, newLast7, escLast7, users);
    }

    private static List<LabelCountDto> labels(List<LabelCount> rows) {
        return rows.stream().map(r -> new LabelCountDto(r.getLabel(), r.getTotal())).toList();
    }

    private static Double round(Double v) {
        return v == null ? null : Math.round(v * 10.0) / 10.0;
    }
}
