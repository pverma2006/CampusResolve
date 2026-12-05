package com.campusresolve.repository;

import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface UserRepository extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = "department")
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRollNoIgnoreCase(String rollNo);

    @EntityGraph(attributePaths = "department")
    List<User> findByRoleAndActiveTrueOrderByFullNameAsc(Role role);

    @EntityGraph(attributePaths = "department")
    List<User> findByRoleInAndDepartment_IdAndActiveTrueOrderByFullNameAsc(Collection<Role> roles, Long departmentId);

    @EntityGraph(attributePaths = "department")
    List<User> findByRoleAndDepartment_IdAndActiveTrueOrderByFullNameAsc(Role role, Long departmentId);

    long countByRole(Role role);

    long countByRoleAndDepartment_Id(Role role, Long departmentId);

    /** Admin user list with optional filters (null = no filter). */
    @EntityGraph(attributePaths = "department")
    @Query("""
            select u from User u
            where (:role is null or u.role = :role)
              and (:departmentId is null or u.department.id = :departmentId)
              and (:q is null or lower(u.fullName) like lower(concat('%', :q, '%'))
                             or lower(u.email)    like lower(concat('%', :q, '%'))
                             or lower(u.rollNo)   like lower(concat('%', :q, '%')))
            """)
    Page<User> search(@Param("role") Role role,
                      @Param("departmentId") Long departmentId,
                      @Param("q") String q,
                      Pageable pageable);

    /** Bulk-import duplicate detection: which of these emails already exist (lower-cased). */
    @Query("select lower(u.email) from User u where lower(u.email) in :emails")
    Set<String> findExistingEmails(@Param("emails") Collection<String> lowerCaseEmails);

    /** Bulk-import duplicate detection: which of these roll numbers already exist (upper-cased). */
    @Query("select upper(u.rollNo) from User u where u.rollNo is not null and upper(u.rollNo) in :rollNos")
    Set<String> findExistingRollNos(@Param("rollNos") Collection<String> upperCaseRollNos);
}
