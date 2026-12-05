package com.campusresolve.dto.reference;

import com.campusresolve.entity.ComplaintCategory;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.RoutingTarget;

/** Keywords are only included for ADMIN views (pass includeKeywords = true). */
public record CategoryDto(Long id,
                          String name,
                          String description,
                          Priority defaultPriority,
                          int slaHours,
                          RoutingTarget routingTarget,
                          boolean confidential,
                          String keywords,
                          boolean active) {

    public static CategoryDto from(ComplaintCategory c, boolean includeKeywords) {
        return new CategoryDto(c.getId(), c.getName(), c.getDescription(), c.getDefaultPriority(), c.getSlaHours(),
                c.getRoutingTarget(), c.isConfidential(), includeKeywords ? c.getKeywords() : null, c.isActive());
    }
}
