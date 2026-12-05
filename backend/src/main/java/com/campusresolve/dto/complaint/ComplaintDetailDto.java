package com.campusresolve.dto.complaint;

import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.RoutingTarget;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Full ticket view. Built by ComplaintService according to the viewer's role:
 * submitter is null when identity must stay masked; internal remarks are
 * stripped for students; accused details are hidden from students' view of staff.
 */
public record ComplaintDetailDto(Long id,
                                 String ticketNo,
                                 String title,
                                 String description,
                                 Long categoryId,
                                 String categoryName,
                                 Long departmentId,
                                 String departmentCode,
                                 Priority priority,
                                 ComplaintStatus status,
                                 RoutingTarget routedToRole,
                                 boolean anonymous,
                                 boolean confidential,
                                 SubmitterDto submitter,
                                 Long assigneeId,
                                 String assigneeName,
                                 String accusedName,
                                 String accusedDescription,
                                 LocalDate incidentDate,
                                 String incidentLocation,
                                 String rejectionReason,
                                 String resolutionRemarks,
                                 Instant dueDate,
                                 boolean overdue,
                                 int escalationLevel,
                                 int reopenCount,
                                 Instant resolvedAt,
                                 Instant createdAt,
                                 Instant updatedAt,
                                 List<HistoryDto> history,
                                 List<EvidenceDto> evidence,
                                 List<AssignmentDto> assignments,
                                 List<EscalationDto> escalations,
                                 FeedbackDto feedback,
                                 boolean canGiveFeedback,
                                 boolean canReopen) {
}
