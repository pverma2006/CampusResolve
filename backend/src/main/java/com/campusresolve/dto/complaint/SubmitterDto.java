package com.campusresolve.dto.complaint;

/**
 * Verified identity of the complainant. Populated only when the viewer may see it:
 * the student themself, staff on a non-anonymous ticket, or ADMIN on a CRITICAL /
 * confidential ticket (that access is written to audit_logs).
 */
public record SubmitterDto(Long id, String name, String rollNo, String email, String mobileNo, String branch) {
}
