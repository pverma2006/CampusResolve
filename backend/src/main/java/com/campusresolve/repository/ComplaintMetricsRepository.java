package com.campusresolve.repository;

import com.campusresolve.entity.Complaint;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Database-portable dashboard metrics (JPQL only, so it runs on MySQL and on PostgreSQL / Neon).
 * Replaces the MySQL-only native ComplaintRepository.averageResolutionHours (timestampdiff).
 */
public interface ComplaintMetricsRepository extends Repository<Complaint, Long> {

    /** (createdAt, resolvedAt) pairs of resolved complaints; null departmentId = all departments. */
    @Query("""
            select c.createdAt, c.resolvedAt from Complaint c
            where c.resolvedAt is not null
              and (:departmentId is null or (c.department.id = :departmentId and c.confidential = false))
            """)
    List<Object[]> resolvedTimestamps(@Param("departmentId") Long departmentId);

    /** Average hours from creation to resolution, or null when nothing is resolved yet. */
    default Double averageResolutionHours(Long departmentId) {
        List<Object[]> rows = resolvedTimestamps(departmentId);
        if (rows.isEmpty()) return null;
        long seconds = 0;
        for (Object[] r : rows) {
            seconds += Duration.between((Instant) r[0], (Instant) r[1]).getSeconds();
        }
        return seconds / 3600.0 / rows.size();
    }
}
