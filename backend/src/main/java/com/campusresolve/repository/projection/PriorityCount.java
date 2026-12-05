package com.campusresolve.repository.projection;

import com.campusresolve.entity.enums.Priority;

public interface PriorityCount {
    Priority getPriority();

    long getTotal();
}
