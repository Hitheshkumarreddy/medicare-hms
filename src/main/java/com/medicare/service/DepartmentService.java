package com.medicare.service;

import com.medicare.dto.DepartmentRequest;
import com.medicare.dto.DepartmentResponse;
import com.medicare.entity.Department;
import com.medicare.exception.BusinessException;
import com.medicare.exception.ResourceNotFoundException;
import com.medicare.repository.DepartmentRepository;
import com.medicare.repository.DoctorRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;

    public DepartmentService(DepartmentRepository departmentRepository, DoctorRepository doctorRepository) {
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> findAll() {
        return departmentRepository.findAllByOrderByNameAsc().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponse findById(Long id) {
        return toResponse(get(id));
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest req) {
        if (departmentRepository.existsByNameIgnoreCase(req.name().trim())) {
            throw new BusinessException("Department '" + req.name() + "' already exists", HttpStatus.CONFLICT);
        }
        Department saved = departmentRepository.save(new Department(req.name().trim(), req.description()));
        return toResponse(saved);
    }

    @Transactional
    public DepartmentResponse update(Long id, DepartmentRequest req) {
        Department dept = get(id);
        if (departmentRepository.existsByNameIgnoreCaseAndIdNot(req.name().trim(), id)) {
            throw new BusinessException("Department '" + req.name() + "' already exists", HttpStatus.CONFLICT);
        }
        dept.setName(req.name().trim());
        dept.setDescription(req.description());
        return toResponse(dept);
    }

    @Transactional
    public void delete(Long id) {
        Department dept = get(id);
        if (doctorRepository.countByDepartmentId(id) > 0) {
            throw new BusinessException("Cannot delete a department that still has doctors assigned",
                    HttpStatus.CONFLICT);
        }
        departmentRepository.delete(dept);
    }

    Department get(Long id) {
        return departmentRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Department", id));
    }

    private DepartmentResponse toResponse(Department d) {
        return new DepartmentResponse(d.getId(), d.getName(), d.getDescription(),
                doctorRepository.countByDepartmentId(d.getId()));
    }
}
