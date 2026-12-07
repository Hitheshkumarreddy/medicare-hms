package com.medicare.repository;

import com.medicare.entity.Doctor;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {

    @EntityGraph(attributePaths = {"user", "department"})
    List<Doctor> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = {"user", "department"})
    List<Doctor> findByActiveTrueOrderByIdAsc();

    @EntityGraph(attributePaths = {"user", "department"})
    List<Doctor> findByDepartmentIdAndActiveTrueOrderByIdAsc(Long departmentId);

    @EntityGraph(attributePaths = {"user", "department"})
    Optional<Doctor> findWithDetailsById(Long id);

    Optional<Doctor> findByUserId(Long userId);

    long countByDepartmentId(Long departmentId);

    long countByActiveTrue();
}
