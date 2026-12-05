package com.campusresolve.dto.dashboard;

import com.campusresolve.dto.common.LabelCountDto;
import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.Priority;

import java.util.List;
import java.util.Map;

/**
 * Role-scoped dashboard numbers, all computed live from MySQL (no mock values).
 * scope = STUDENT | FACULTY | HOD | ADMIN. Fields not relevant to a scope are null
 * and omitted from JSON (spring.jackson.default-property-inclusion=non_null).
 */
public record DashboardStatsDto(String scope,
                                long total,
                                long open,
                                long resolved,
                                long rejected,
                                long escalated,
                                long overdue,
                                Map<ComplaintStatus, Long> byStatus,
                                Map<Priority, Long> byPriority,
                                Double avgResolutionHours,
                                Double avgRating,
                                List<LabelCountDto> byCategory,
                                List<LabelCountDto> byDepartment,
                                Long confidentialOpen,
                                Long newLast7Days,
                                Long escalationsLast7Days,
                                Map<String, Long> userCounts) {
}
