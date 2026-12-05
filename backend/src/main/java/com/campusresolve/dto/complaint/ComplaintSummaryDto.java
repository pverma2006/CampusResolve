package com.campusresolve.dto.complaint;

import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.RoutingTarget;

import java.time.Instant;

/** Queue / list row. Carries no complainant identity. */
public record ComplaintSummaryDto(Long id,
                                  String ticketNo,
                                  String title,
                                  Long categoryId,
                                  String categoryName,
                                  String departmentCode,
                                  Priority priority,
                                  ComplaintStatus status,
                                  RoutingTarget routedToRole,
                                  boolean anonymous,
                                  boolean confidential,
                                  Long assigneeId,
                                  String assigneeName,
                                  Instant dueDate,
                                  boolean overdue,
                                  int escalationLevel,
                                  Instant createdAt,
                                  Instant updatedAt) {
}
