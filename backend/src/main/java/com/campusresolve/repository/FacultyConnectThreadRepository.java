package com.campusresolve.repository;

import com.campusresolve.entity.FacultyConnectThread;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FacultyConnectThreadRepository extends JpaRepository<FacultyConnectThread, Long> {

    @EntityGraph(attributePaths = "faculty")
    List<FacultyConnectThread> findByStudent_IdOrderByLastMessageAtDesc(Long studentId);

    /** Faculty-facing: student is deliberately not fetched. */
    List<FacultyConnectThread> findByFaculty_IdOrderByLastMessageAtDesc(Long facultyId);

    boolean existsByStudentAlias(String alias);
}
