package com.medicare.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalTime;

/**
 * Used for both creating and updating a doctor.
 * Password is mandatory only on create (checked in the service layer).
 */
public record DoctorRequest(
        @NotBlank(message = "Full name is required") @Size(max = 100) String fullName,
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email") String email,
        @Size(min = 6, max = 64, message = "Password must be 6-64 characters") String password,
        @Pattern(regexp = "^[0-9+\\- ]{7,15}$", message = "Enter a valid phone number") String phone,
        @NotNull(message = "Department is required") Long departmentId,
        @NotBlank(message = "Specialization is required") @Size(max = 100) String specialization,
        @NotNull @Min(0) @Max(60) Integer experienceYears,
        @NotNull @DecimalMin(value = "0.0", message = "Fee cannot be negative") BigDecimal consultationFee,
        @NotNull(message = "Start time is required") LocalTime availableFrom,
        @NotNull(message = "End time is required") LocalTime availableTo,
        @NotNull @Min(value = 10, message = "Slot must be at least 10 minutes")
        @Max(value = 120, message = "Slot cannot exceed 120 minutes") Integer slotMinutes,
        @Size(max = 500) String bio) {
}
