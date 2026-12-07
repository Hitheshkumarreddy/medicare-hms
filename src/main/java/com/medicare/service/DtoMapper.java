package com.medicare.service;

import com.medicare.dto.AppointmentResponse;
import com.medicare.dto.DoctorResponse;
import com.medicare.dto.UserResponse;
import com.medicare.entity.AppUser;
import com.medicare.entity.Appointment;
import com.medicare.entity.Doctor;

/** Converts entities to API response objects (entities are never exposed directly). */
public final class DtoMapper {

    private DtoMapper() {
    }

    public static UserResponse toUser(AppUser u, Long doctorId) {
        return new UserResponse(u.getId(), u.getFullName(), u.getEmail(), u.getPhone(), u.getRole(), doctorId);
    }

    public static DoctorResponse toDoctor(Doctor d) {
        return new DoctorResponse(
                d.getId(), d.getUser().getId(), d.getUser().getFullName(), d.getUser().getEmail(),
                d.getUser().getPhone(), d.getDepartment().getId(), d.getDepartment().getName(),
                d.getSpecialization(), d.getExperienceYears(), d.getConsultationFee(),
                d.getAvailableFrom(), d.getAvailableTo(), d.getSlotMinutes(), d.getBio(), d.isActive());
    }

    public static AppointmentResponse toAppointment(Appointment a) {
        Doctor d = a.getDoctor();
        AppUser p = a.getPatient();
        return new AppointmentResponse(
                a.getId(), p.getId(), p.getFullName(), p.getEmail(), p.getPhone(),
                d.getId(), d.getUser().getFullName(), d.getDepartment().getName(), d.getConsultationFee(),
                a.getAppointmentDate(), a.getAppointmentTime(), a.getReason(), a.getStatus(),
                a.getDoctorNotes(), a.getCreatedAt());
    }
}
