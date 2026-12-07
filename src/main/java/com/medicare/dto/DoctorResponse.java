package com.medicare.dto;

import java.math.BigDecimal;
import java.time.LocalTime;

public record DoctorResponse(
        Long id, Long userId, String fullName, String email, String phone,
        Long departmentId, String departmentName, String specialization,
        Integer experienceYears, BigDecimal consultationFee,
        LocalTime availableFrom, LocalTime availableTo, Integer slotMinutes,
        String bio, boolean active) {
}
