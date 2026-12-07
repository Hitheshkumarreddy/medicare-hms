package com.medicare.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;

public record AppointmentRequest(
        @NotNull(message = "Doctor is required") Long doctorId,
        @NotNull(message = "Date is required")
        @FutureOrPresent(message = "Date cannot be in the past") LocalDate appointmentDate,
        @NotNull(message = "Time slot is required") LocalTime appointmentTime,
        @NotBlank(message = "Please describe the reason for the visit")
        @Size(max = 500, message = "Reason must be under 500 characters") String reason) {
}
