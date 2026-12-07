package com.medicare;

import com.medicare.config.AppClock;

import com.medicare.dto.AppointmentRequest;
import com.medicare.dto.AppointmentResponse;
import com.medicare.dto.StatusUpdateRequest;
import com.medicare.entity.AppUser;
import com.medicare.entity.AppointmentStatus;
import com.medicare.entity.Doctor;
import com.medicare.entity.Role;
import com.medicare.exception.BusinessException;
import com.medicare.repository.DoctorRepository;
import com.medicare.repository.UserRepository;
import com.medicare.service.AppointmentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AppointmentServiceTest {

    @Autowired AppointmentService appointmentService;
    @Autowired UserRepository userRepository;
    @Autowired DoctorRepository doctorRepository;

    private LocalDate futureWorkingDay() {
        LocalDate d = LocalDate.now(AppClock.ZONE).plusDays(20);
        return DayOfWeek.SUNDAY.equals(d.getDayOfWeek()) ? d.plusDays(1) : d;
    }

    private AppUser patient() {
        return userRepository.findByEmailIgnoreCase("patient@medicare.com").orElseThrow();
    }

    private Doctor doctor() {
        return doctorRepository.findByActiveTrueOrderByIdAsc().get(0);
    }

    @Test
    void bookingSucceedsForFreeSlot() {
        Doctor doctor = doctor();
        AppointmentResponse res = appointmentService.book(patient(),
                new AppointmentRequest(doctor.getId(), futureWorkingDay(), doctor.getAvailableFrom(), "Checkup"));
        assertEquals(AppointmentStatus.BOOKED, res.status());
    }

    @Test
    void doubleBookingSameSlotIsRejected() {
        Doctor doctor = doctor();
        LocalDate date = futureWorkingDay();
        appointmentService.book(patient(),
                new AppointmentRequest(doctor.getId(), date, doctor.getAvailableFrom(), "First"));

        AppUser other = userRepository.save(new AppUser("Test Patient", "test.patient@medicare.com",
                "x", null, Role.PATIENT));
        AppointmentRequest sameSlot = new AppointmentRequest(doctor.getId(), date, doctor.getAvailableFrom(), "Second");
        assertThrows(BusinessException.class, () -> appointmentService.book(other, sameSlot));
    }

    @Test
    void invalidSlotTimeIsRejected() {
        Doctor doctor = doctor();
        AppUser patient = patient();
        AppointmentRequest oddTime = new AppointmentRequest(doctor.getId(), futureWorkingDay(),
                doctor.getAvailableFrom().plusMinutes(7), "Odd time");
        assertThrows(BusinessException.class, () -> appointmentService.book(patient, oddTime));
    }

    @Test
    void completedAppointmentCannotBeCancelled() {
        Doctor doctor = doctor();
        AppointmentResponse booked = appointmentService.book(patient(),
                new AppointmentRequest(doctor.getId(), futureWorkingDay(), doctor.getAvailableFrom(), "Visit"));
        AppUser admin = userRepository.findByEmailIgnoreCase("admin@medicare.com").orElseThrow();

        Long id = booked.id();
        appointmentService.updateStatus(admin, id, new StatusUpdateRequest(AppointmentStatus.COMPLETED, "ok"));
        assertThrows(BusinessException.class, () -> appointmentService.cancel(admin, id));
    }
}
