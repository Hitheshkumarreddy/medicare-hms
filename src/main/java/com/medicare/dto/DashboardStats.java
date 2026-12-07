package com.medicare.dto;

import java.util.Map;

public record DashboardStats(
        long totalPatients,
        long totalDoctors,
        long totalDepartments,
        long totalAppointments,
        long todayAppointments,
        Map<String, Long> appointmentsByStatus,
        Map<String, Long> appointmentsByDepartment) {
}
