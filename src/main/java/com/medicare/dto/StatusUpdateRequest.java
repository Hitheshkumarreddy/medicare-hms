package com.medicare.dto;

import com.medicare.entity.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StatusUpdateRequest(
        @NotNull(message = "Status is required") AppointmentStatus status,
        @Size(max = 1000, message = "Notes must be under 1000 characters") String notes) {
}
