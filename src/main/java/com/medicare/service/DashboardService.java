package com.medicare.service;

import com.medicare.config.AppClock;

import com.medicare.dto.DashboardStats;
import com.medicare.entity.AppointmentStatus;
import com.medicare.entity.Role;
import com.medicare.repository.AppointmentRepository;
import com.medicare.repository.DepartmentRepository;
import com.medicare.repository.DoctorRepository;
import com.medicare.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class DashboardService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final DepartmentRepository departmentRepository;
    private final AppointmentRepository appointmentRepository;

    public DashboardService(UserRepository userRepository, DoctorRepository doctorRepository,
                            DepartmentRepository departmentRepository, AppointmentRepository appointmentRepository) {
        this.userRepository = userRepository;
        this.doctorRepository = doctorRepository;
        this.departmentRepository = departmentRepository;
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional(readOnly = true)
    public DashboardStats stats() {
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (AppointmentStatus s : AppointmentStatus.values()) {
            byStatus.put(s.name(), appointmentRepository.countByStatus(s));
        }
        Map<String, Long> byDept = new LinkedHashMap<>();
        for (Object[] row : appointmentRepository.countGroupedByDepartment()) {
            byDept.put((String) row[0], ((Number) row[1]).longValue());
        }
        return new DashboardStats(
                userRepository.countByRole(Role.PATIENT),
                doctorRepository.countByActiveTrue(),
                departmentRepository.count(),
                appointmentRepository.count(),
                appointmentRepository.countByAppointmentDate(LocalDate.now(AppClock.ZONE)),
                byStatus,
                byDept);
    }
}
