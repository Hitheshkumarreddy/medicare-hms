package com.medicare.controller;

import com.medicare.dto.AppointmentResponse;
import com.medicare.dto.DashboardStats;
import com.medicare.dto.DoctorResponse;
import com.medicare.entity.AppointmentStatus;
import com.medicare.service.AppointmentService;
import com.medicare.service.DashboardService;
import com.medicare.service.DoctorService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final DashboardService dashboardService;
    private final DoctorService doctorService;
    private final AppointmentService appointmentService;

    public AdminController(DashboardService dashboardService, DoctorService doctorService,
                           AppointmentService appointmentService) {
        this.dashboardService = dashboardService;
        this.doctorService = doctorService;
        this.appointmentService = appointmentService;
    }

    @GetMapping("/stats")
    public DashboardStats stats() {
        return dashboardService.stats();
    }

    /** All doctors including deactivated ones. */
    @GetMapping("/doctors")
    public List<DoctorResponse> doctors() {
        return doctorService.findAllForAdmin();
    }

    @GetMapping("/appointments")
    public List<AppointmentResponse> appointments(
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) Long doctorId) {
        return appointmentService.search(status, date, doctorId);
    }
}
