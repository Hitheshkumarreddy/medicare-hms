package com.medicare.dto;

import com.medicare.entity.Role;

public record UserResponse(Long id, String fullName, String email, String phone, Role role, Long doctorId) {
}
