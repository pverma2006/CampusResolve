package com.campusresolve.entity.enums;

import java.util.EnumSet;
import java.util.Set;

public enum ComplaintStatus {
    SUBMITTED, UNDER_REVIEW, ASSIGNED, IN_PROGRESS, RESOLVED, REJECTED, REOPENED, ESCALATED;

    /** Statuses after which no SLA / escalation applies. */
    public static final Set<ComplaintStatus> CLOSED = EnumSet.of(RESOLVED, REJECTED);

    public boolean isClosed() {
        return CLOSED.contains(this);
    }
}
