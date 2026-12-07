package com.medicare.service;

import com.medicare.config.AppClock;

import com.medicare.dto.AppointmentRequest;
import com.medicare.dto.AppointmentResponse;
import com.medicare.dto.StatusUpdateRequest;
import com.medicare.entity.*;
import com.medicare.exception.BusinessException;
import com.medicare.exception.ResourceNotFoundException;
import com.medicare.repository.AppointmentRepository;
import com.medicare.repository.DoctorRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Core business logic of the system.
 *
 * Booking rules:
 *  - doctor must be active, date cannot be in the past and cannot be a Sunday
 *  - time must be one of the doctor's slot start times, and not already passed today
 *  - a doctor slot can be held by only one non-cancelled appointment
 *  - a patient cannot hold two appointments at the same date and time
 *
 * Status workflow:  BOOKED -> CONFIRMED -> COMPLETED,  BOOKED/CONFIRMED -> CANCELLED
 */
@Service
public class AppointmentService {

    private static final Map<AppointmentStatus, Set<AppointmentStatus>> ALLOWED = Map.of(
            AppointmentStatus.BOOKED, Set.of(AppointmentStatus.CONFIRMED, AppointmentStatus.COMPLETED, AppointmentStatus.CANCELLED),
            AppointmentStatus.CONFIRMED, Set.of(AppointmentStatus.COMPLETED, AppointmentStatus.CANCELLED),
            AppointmentStatus.COMPLETED, Set.of(),
            AppointmentStatus.CANCELLED, Set.of());

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorService doctorService;

    public AppointmentService(AppointmentRepository appointmentRepository, DoctorRepository doctorRepository,
                              DoctorService doctorService) {
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.doctorService = doctorService;
    }

    @Transactional
    public AppointmentResponse book(AppUser patient, AppointmentRequest req) {
        if (patient.getRole() != Role.PATIENT) {
            throw new BusinessException("Only patients can book appointments", HttpStatus.FORBIDDEN);
        }
        Doctor doctor = doctorService.get(req.doctorId());
        LocalDate date = req.appointmentDate();
        LocalTime time = req.appointmentTime().withSecond(0).withNano(0);

        if (!doctor.isActive()) {
            throw new BusinessException("This doctor is not accepting appointments right now");
        }
        if (date.isBefore(LocalDate.now(AppClock.ZONE))) {
            throw new BusinessException("Appointment date cannot be in the past");
        }
        if (DayOfWeek.SUNDAY.equals(date.getDayOfWeek())) {
            throw new BusinessException("The hospital OPD is closed on Sundays");
        }
        if (date.isAfter(LocalDate.now(AppClock.ZONE).plusDays(60))) {
            throw new BusinessException("Appointments can be booked at most 60 days in advance");
        }
        if (!DoctorService.allSlots(doctor).contains(time)) {
            throw new BusinessException("Selected time is not a valid slot for this doctor");
        }
        if (!LocalDateTime.of(date, time).isAfter(LocalDateTime.now(AppClock.ZONE))) {
            throw new BusinessException("This time slot has already passed");
        }
        if (appointmentRepository.existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                doctor.getId(), date, time, AppointmentStatus.CANCELLED)) {
            throw new BusinessException("This slot was just booked by someone else. Please pick another.",
                    HttpStatus.CONFLICT);
        }
        if (appointmentRepository.existsByPatientIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
                patient.getId(), date, time, AppointmentStatus.CANCELLED)) {
            throw new BusinessException("You already have another appointment at this time", HttpStatus.CONFLICT);
        }

        Appointment appt = new Appointment();
        appt.setPatient(patient);
        appt.setDoctor(doctor);
        appt.setAppointmentDate(date);
        appt.setAppointmentTime(time);
        appt.setReason(req.reason().trim());
        appt.setStatus(AppointmentStatus.BOOKED);
        return DtoMapper.toAppointment(appointmentRepository.save(appt));
    }

    /** Patients see their own appointments, doctors see their patients' appointments, admins see all. */
    @Transactional(readOnly = true)
    public List<AppointmentResponse> findMine(AppUser user) {
        List<Appointment> list = switch (user.getRole()) {
            case PATIENT -> appointmentRepository.findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(user.getId());
            case DOCTOR -> appointmentRepository.findByDoctorIdOrderByAppointmentDateDescAppointmentTimeDesc(
                    doctorIdOf(user));
            case ADMIN -> appointmentRepository.findAllByOrderByAppointmentDateDescAppointmentTimeDesc();
        };
        return list.stream().map(DtoMapper::toAppointment).toList();
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> search(AppointmentStatus status, LocalDate date, Long doctorId) {
        return appointmentRepository.findAllByOrderByAppointmentDateDescAppointmentTimeDesc().stream()
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> date == null || a.getAppointmentDate().equals(date))
                .filter(a -> doctorId == null || a.getDoctor().getId().equals(doctorId))
                .map(DtoMapper::toAppointment)
                .toList();
    }

    @Transactional(readOnly = true)
    public AppointmentResponse findById(AppUser user, Long id) {
        Appointment appt = get(id);
        checkAccess(user, appt);
        return DtoMapper.toAppointment(appt);
    }

    /** Patient cancels their own upcoming appointment (admins may cancel any). */
    @Transactional
    public AppointmentResponse cancel(AppUser user, Long id) {
        Appointment appt = get(id);
        checkAccess(user, appt);
        if (user.getRole() == Role.PATIENT
                && !LocalDateTime.of(appt.getAppointmentDate(), appt.getAppointmentTime()).isAfter(LocalDateTime.now(AppClock.ZONE))) {
            throw new BusinessException("Past appointments cannot be cancelled");
        }
        transition(appt, AppointmentStatus.CANCELLED);
        return DtoMapper.toAppointment(appt);
    }

    /** Doctor (own appointments) or admin moves the appointment through its workflow. */
    @Transactional
    public AppointmentResponse updateStatus(AppUser user, Long id, StatusUpdateRequest req) {
        if (user.getRole() == Role.PATIENT) {
            throw new AccessDeniedException("Patients cannot change appointment status");
        }
        Appointment appt = get(id);
        checkAccess(user, appt);
        transition(appt, req.status());
        if (req.notes() != null && !req.notes().isBlank()) {
            appt.setDoctorNotes(req.notes().trim());
        }
        return DtoMapper.toAppointment(appt);
    }

    private void transition(Appointment appt, AppointmentStatus target) {
        AppointmentStatus current = appt.getStatus();
        if (current == target) {
            throw new BusinessException("Appointment is already " + current);
        }
        if (!ALLOWED.get(current).contains(target)) {
            throw new BusinessException("Cannot change appointment from " + current + " to " + target);
        }
        appt.setStatus(target);
    }

    private void checkAccess(AppUser user, Appointment appt) {
        boolean allowed = switch (user.getRole()) {
            case ADMIN -> true;
            case PATIENT -> appt.getPatient().getId().equals(user.getId());
            case DOCTOR -> appt.getDoctor().getId().equals(doctorIdOf(user));
        };
        if (!allowed) {
            throw new AccessDeniedException("Not your appointment");
        }
    }

    private Long doctorIdOf(AppUser user) {
        return doctorRepository.findByUserId(user.getId())
                .map(Doctor::getId)
                .orElseThrow(() -> new ResourceNotFoundException("No doctor profile linked to this account"));
    }

    private Appointment get(Long id) {
        return appointmentRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
    }
}
