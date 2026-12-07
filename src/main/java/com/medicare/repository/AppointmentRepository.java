package com.medicare.repository;

import com.medicare.entity.Appointment;
import com.medicare.entity.AppointmentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.department"})
    List<Appointment> findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(Long patientId);

    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.department"})
    List<Appointment> findByDoctorIdOrderByAppointmentDateDescAppointmentTimeDesc(Long doctorId);

    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.department"})
    List<Appointment> findAllByOrderByAppointmentDateDescAppointmentTimeDesc();

    @EntityGraph(attributePaths = {"patient", "doctor", "doctor.user", "doctor.department"})
    Optional<Appointment> findWithDetailsById(Long id);

    List<Appointment> findByDoctorIdAndAppointmentDateAndStatusNot(Long doctorId, LocalDate date, AppointmentStatus status);

    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
            Long doctorId, LocalDate date, LocalTime time, AppointmentStatus status);

    boolean existsByPatientIdAndAppointmentDateAndAppointmentTimeAndStatusNot(
            Long patientId, LocalDate date, LocalTime time, AppointmentStatus status);

    long countByStatus(AppointmentStatus status);

    long countByAppointmentDate(LocalDate date);

    @Query("select d.name, count(a) from Appointment a join a.doctor doc join doc.department d group by d.name order by count(a) desc")
    List<Object[]> countGroupedByDepartment();
}
