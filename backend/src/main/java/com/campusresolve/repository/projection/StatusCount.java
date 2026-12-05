package com.campusresolve.repository.projection;

import com.campusresolve.entity.enums.ComplaintStatus;

public interface StatusCount {
    ComplaintStatus getStatus();

    long getTotal();
}
