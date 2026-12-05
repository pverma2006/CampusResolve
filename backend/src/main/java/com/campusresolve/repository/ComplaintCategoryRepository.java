package com.campusresolve.repository;

import com.campusresolve.entity.ComplaintCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplaintCategoryRepository extends JpaRepository<ComplaintCategory, Long> {

    Optional<ComplaintCategory> findByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCase(String name);

    List<ComplaintCategory> findAllByActiveTrueOrderByNameAsc();

    List<ComplaintCategory> findAllByOrderByNameAsc();
}
