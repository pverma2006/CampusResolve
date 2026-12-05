package com.campusresolve.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Auto-escalation: every run (app.escalation.cron, default every 15 min) moves unresolved tickets
 * past due_date to ESCALATED one tier up (FACULTY -> HOD -> ADMIN) and records an escalations row.
 * Each ticket is escalated in its own transaction so one failure does not block the rest.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EscalationScheduler {

    private final ComplaintService complaintService;

    @Value("${app.escalation.enabled:true}")
    private boolean enabled;

    @Scheduled(cron = "${app.escalation.cron}")
    public void scheduledRun() {
        if (enabled) runNow();
    }

    /** Also exposed to ADMIN via POST /api/admin/escalations/run. Returns number escalated. */
    public int runNow() {
        List<Long> ids = complaintService.overdueComplaintIds();
        int escalated = 0;
        for (Long id : ids) {
            try {
                if (complaintService.autoEscalate(id)) escalated++;
            } catch (Exception e) {
                log.error("Auto-escalation failed for complaint {}", id, e);
            }
        }
        if (escalated > 0) log.info("Auto-escalated {} overdue complaint(s)", escalated);
        return escalated;
    }
}
