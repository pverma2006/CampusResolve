package com.campusresolve.repository.projection;

/** Generic (label, count) pair, e.g. complaints per category or per department. */
public interface LabelCount {
    String getLabel();

    long getTotal();
}
