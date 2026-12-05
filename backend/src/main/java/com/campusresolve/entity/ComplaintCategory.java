package com.campusresolve.entity;

import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.RoutingTarget;
import jakarta.persistence.*;
import lombok.*;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Entity
@Table(name = "complaint_categories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComplaintCategory extends BaseTimestamps {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_priority", nullable = false, length = 10)
    private Priority defaultPriority;

    @Column(name = "sla_hours", nullable = false)
    private int slaHours;

    @Enumerated(EnumType.STRING)
    @Column(name = "routing_target", nullable = false, length = 10)
    private RoutingTarget routingTarget;

    /** TRUE => complaints in this category are hidden from Faculty and HOD. */
    @Builder.Default
    @Column(nullable = false)
    private boolean confidential = false;

    /** Comma-separated keywords. */
    @Column(length = 1000)
    private String keywords;

    @Builder.Default
    @Column(nullable = false)
    private boolean active = true;

    public List<String> keywordList() {
        if (keywords == null || keywords.isBlank()) return List.of();
        return Arrays.stream(keywords.split(","))
                .map(k -> k.trim().toLowerCase(Locale.ROOT))
                .filter(k -> !k.isEmpty())
                .toList();
    }
}
