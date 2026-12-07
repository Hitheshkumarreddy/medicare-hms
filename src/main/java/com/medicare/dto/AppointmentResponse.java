package com.medicare.dto;

import com.medicare.entity.AppointmentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record AppointmentResponse(
        Long id,
        Long patientId, String patientName, String patientEmail, String patientPhone,
        Long doctorId, String doctorName, String departmentName, BigDecimal consultationFee,
        LocalDate appointmentDate, LocalTime appointmentTime,
        String reason, AppointmentStatus status, String doctorNotes,
        LocalDateTime createdAt) {
}
