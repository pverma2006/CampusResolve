package com.campusresolve.entity.enums;

/** Incident importance hierarchy. {@link #getRank()} matches complaints.priority_rank (1 = most urgent). */
public enum Priority {
    CRITICAL(1), HIGH(2), MEDIUM(3), LOW(4);

    private final int rank;

    Priority(int rank) {
        this.rank = rank;
    }

    public int getRank() {
        return rank;
    }
}
