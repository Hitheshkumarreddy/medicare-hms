package com.medicare.service;

import com.medicare.dto.RegisterRequest;
import com.medicare.dto.UserResponse;
import com.medicare.entity.AppUser;
import com.medicare.entity.Doctor;
import com.medicare.entity.Role;
import com.medicare.exception.BusinessException;
import com.medicare.repository.DoctorRepository;
import com.medicare.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, DoctorRepository doctorRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.doctorRepository = doctorRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Public self-registration always creates a PATIENT account. */
    @Transactional
    public UserResponse registerPatient(RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("An account with this email already exists", HttpStatus.CONFLICT);
        }
        AppUser user = new AppUser(req.fullName().trim(), email, passwordEncoder.encode(req.password()),
                blankToNull(req.phone()), Role.PATIENT);
        return DtoMapper.toUser(userRepository.save(user), null);
    }

    @Transactional(readOnly = true)
    public UserResponse describe(AppUser user) {
        Long doctorId = user.getRole() == Role.DOCTOR
                ? doctorRepository.findByUserId(user.getId()).map(Doctor::getId).orElse(null)
                : null;
        return DtoMapper.toUser(user, doctorId);
    }

    static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
