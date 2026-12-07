package com.medicare.service;

import com.medicare.config.AppClock;

import com.medicare.dto.DoctorRequest;
import com.medicare.dto.DoctorResponse;
import com.medicare.entity.*;
import com.medicare.exception.BusinessException;
import com.medicare.exception.ResourceNotFoundException;
import com.medicare.repository.AppointmentRepository;
import com.medicare.repository.DoctorRepository;
import com.medicare.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final DepartmentService departmentService;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(DoctorRepository doctorRepository, UserRepository userRepository,
                         AppointmentRepository appointmentRepository, DepartmentService departmentService,
                         PasswordEncoder passwordEncoder) {
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.departmentService = departmentService;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public List<DoctorResponse> findActive(Long departmentId) {
        List<Doctor> doctors = departmentId == null
                ? doctorRepository.findByActiveTrueOrderByIdAsc()
                : doctorRepository.findByDepartmentIdAndActiveTrueOrderByIdAsc(departmentId);
        return doctors.stream().map(DtoMapper::toDoctor).toList();
    }

    @Transactional(readOnly = true)
    public List<DoctorResponse> findAllForAdmin() {
        return doctorRepository.findAllByOrderByIdAsc().stream().map(DtoMapper::toDoctor).toList();
    }

    @Transactional(readOnly = true)
    public DoctorResponse findById(Long id) {
        return DtoMapper.toDoctor(get(id));
    }

    @Transactional
    public DoctorResponse create(DoctorRequest req) {
        if (req.password() == null || req.password().isBlank()) {
            throw new BusinessException("Password is required for a new doctor account");
        }
        String email = req.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("An account with this email already exists", HttpStatus.CONFLICT);
        }
        validateHours(req.availableFrom(), req.availableTo(), req.slotMinutes());

        AppUser user = userRepository.save(new AppUser(req.fullName().trim(), email,
                passwordEncoder.encode(req.password()), AuthService.blankToNull(req.phone()), Role.DOCTOR));
        Doctor doctor = new Doctor();
        doctor.setUser(user);
        apply(doctor, req);
        return DtoMapper.toDoctor(doctorRepository.save(doctor));
    }

    @Transactional
    public DoctorResponse update(Long id, DoctorRequest req) {
        Doctor doctor = get(id);
        AppUser user = doctor.getUser();
        String email = req.email().trim().toLowerCase();
        if (!email.equalsIgnoreCase(user.getEmail()) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new BusinessException("An account with this email already exists", HttpStatus.CONFLICT);
        }
        validateHours(req.availableFrom(), req.availableTo(), req.slotMinutes());
        user.setFullName(req.fullName().trim());
        user.setEmail(email);
        user.setPhone(AuthService.blankToNull(req.phone()));
        if (req.password() != null && !req.password().isBlank()) {
            user.setPassword(passwordEncoder.encode(req.password()));
        }
        apply(doctor, req);
        return DtoMapper.toDoctor(doctor);
    }

    /** Doctors with history are never hard-deleted; they are deactivated so records stay intact. */
    @Transactional
    public DoctorResponse toggleActive(Long id) {
        Doctor doctor = get(id);
        doctor.setActive(!doctor.isActive());
        return DtoMapper.toDoctor(doctor);
    }

    /** Free slots for a doctor on a date (excludes booked slots, Sundays, and past times today). */
    @Transactional(readOnly = true)
    public List<LocalTime> availableSlots(Long doctorId, LocalDate date) {
        Doctor doctor = get(doctorId);
        LocalDate today = LocalDate.now(AppClock.ZONE);
        if (!doctor.isActive() || date.isBefore(today) || DayOfWeek.SUNDAY.equals(date.getDayOfWeek())) {
            return List.of();
        }
        Set<LocalTime> taken = appointmentRepository
                .findByDoctorIdAndAppointmentDateAndStatusNot(doctorId, date, AppointmentStatus.CANCELLED)
                .stream().map(Appointment::getAppointmentTime).collect(Collectors.toSet());

        LocalTime now = LocalTime.now(AppClock.ZONE);
        List<LocalTime> slots = new ArrayList<>();
        for (LocalTime t : allSlots(doctor)) {
            boolean past = date.equals(today) && !t.isAfter(now);
            if (!past && !taken.contains(t)) {
                slots.add(t);
            }
        }
        return slots;
    }

    /** Every slot start time in a doctor's working hours. */
    static List<LocalTime> allSlots(Doctor doctor) {
        List<LocalTime> slots = new ArrayList<>();
        LocalTime t = doctor.getAvailableFrom();
        int step = doctor.getSlotMinutes();
        while (!t.plusMinutes(step).isAfter(doctor.getAvailableTo())) {
            slots.add(t);
            LocalTime next = t.plusMinutes(step);
            if (next.isBefore(t)) break; // wrapped past midnight
            t = next;
        }
        return slots;
    }

    Doctor get(Long id) {
        return doctorRepository.findWithDetailsById(id).orElseThrow(() -> new ResourceNotFoundException("Doctor", id));
    }

    private void apply(Doctor doctor, DoctorRequest req) {
        doctor.setDepartment(departmentService.get(req.departmentId()));
        doctor.setSpecialization(req.specialization().trim());
        doctor.setExperienceYears(req.experienceYears());
        doctor.setConsultationFee(req.consultationFee());
        doctor.setAvailableFrom(req.availableFrom());
        doctor.setAvailableTo(req.availableTo());
        doctor.setSlotMinutes(req.slotMinutes());
        doctor.setBio(req.bio());
    }

    private void validateHours(LocalTime from, LocalTime to, int slotMinutes) {
        if (!from.isBefore(to)) {
            throw new BusinessException("Working hours: start time must be before end time");
        }
        if (from.plusMinutes(slotMinutes).isAfter(to)) {
            throw new BusinessException("Working hours are shorter than a single slot");
        }
    }
}
