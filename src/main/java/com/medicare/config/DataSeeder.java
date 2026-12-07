package com.medicare.config;

import com.medicare.entity.*;
import com.medicare.repository.AppointmentRepository;
import com.medicare.repository.DepartmentRepository;
import com.medicare.repository.DoctorRepository;
import com.medicare.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/** Loads demo data the first time the application starts on an empty database. */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final PasswordEncoder encoder;

    /* Demo account passwords come from configuration (application.properties), never from code. */
    private final String adminPassword;
    private final String doctorPassword;
    private final String patientPassword;

    public DataSeeder(UserRepository userRepository, DepartmentRepository departmentRepository,
                      DoctorRepository doctorRepository, AppointmentRepository appointmentRepository,
                      PasswordEncoder encoder,
                      @Value("${medicare.demo.admin-password}") String adminPassword,
                      @Value("${medicare.demo.doctor-password}") String doctorPassword,
                      @Value("${medicare.demo.patient-password}") String patientPassword) {
        this.adminPassword = adminPassword;
        this.doctorPassword = doctorPassword;
        this.patientPassword = patientPassword;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }
        log.info("Empty database detected - loading demo data");

        userRepository.save(new AppUser("Hospital Admin", "admin@medicare.com",
                encoder.encode(adminPassword), "9876500000", Role.ADMIN));

        Department cardio = departmentRepository.save(new Department("Cardiology",
                "Heart and blood vessel care: ECG, echo, hypertension and cardiac check-ups."));
        Department neuro = departmentRepository.save(new Department("Neurology",
                "Brain, spine and nerve disorders including migraine, epilepsy and stroke care."));
        Department ortho = departmentRepository.save(new Department("Orthopedics",
                "Bones, joints and sports injuries, fractures and physiotherapy referrals."));
        Department peds = departmentRepository.save(new Department("Pediatrics",
                "Complete healthcare for infants, children and adolescents."));
        Department derma = departmentRepository.save(new Department("Dermatology",
                "Skin, hair and nail conditions, allergies and cosmetic dermatology."));

        Doctor priya = doctor("Dr. Priya Sharma", "priya.sharma@medicare.com", "9876511111", cardio,
                "Interventional Cardiologist", 14, "800", "09:00", "13:00", 30,
                "MD, DM (Cardiology). Special interest in preventive cardiology.");
        Doctor arjun = doctor("Dr. Arjun Rao", "arjun.rao@medicare.com", "9876522222", neuro,
                "Neurologist", 10, "900", "10:00", "16:00", 30,
                "DM Neurology. Treats headache disorders and epilepsy.");
        Doctor kavya = doctor("Dr. Kavya Iyer", "kavya.iyer@medicare.com", "9876533333", ortho,
                "Orthopedic Surgeon", 8, "700", "14:00", "18:00", 20,
                "MS Ortho. Sports injuries and arthroscopy.");
        doctor("Dr. Rahul Menon", "rahul.menon@medicare.com", "9876544444", peds,
                "Pediatrician", 12, "600", "09:00", "12:00", 15,
                "MD Pediatrics. Child development and vaccinations.");
        doctor("Dr. Sneha Kulkarni", "sneha.kulkarni@medicare.com", "9876555555", derma,
                "Dermatologist", 6, "650", "11:00", "17:00", 20,
                "MD Dermatology. Acne, eczema and hair-loss treatment.");

        AppUser ananya = userRepository.save(new AppUser("Ananya Gupta", "patient@medicare.com",
                encoder.encode(patientPassword), "9876566666", Role.PATIENT));
        AppUser vikram = userRepository.save(new AppUser("Vikram Singh", "vikram@medicare.com",
                encoder.encode(patientPassword), "9876577777", Role.PATIENT));

        LocalDate d1 = nextWorkingDay(LocalDate.now(AppClock.ZONE).plusDays(1));
        LocalDate d2 = nextWorkingDay(d1.plusDays(1));
        LocalDate past = previousWorkingDay(LocalDate.now(AppClock.ZONE).minusDays(3));

        appointment(ananya, priya, d1, "09:30", "Chest discomfort after exercise", AppointmentStatus.CONFIRMED, null);
        appointment(ananya, kavya, d2, "14:40", "Knee pain while climbing stairs", AppointmentStatus.BOOKED, null);
        appointment(ananya, arjun, past, "10:00", "Frequent headaches", AppointmentStatus.COMPLETED,
                "Tension-type headache. Advised sleep hygiene, hydration; follow up in 4 weeks.");
        appointment(vikram, priya, d1, "10:00", "Routine BP check-up", AppointmentStatus.BOOKED, null);
        appointment(vikram, arjun, d2, "11:00", "Numbness in left hand", AppointmentStatus.BOOKED, null);
        appointment(vikram, kavya, past, "15:00", "Ankle sprain follow-up", AppointmentStatus.CANCELLED, null);

        log.info("Demo data loaded (see README for demo logins)");
    }

    private Doctor doctor(String name, String email, String phone, Department dept, String spec, int exp,
                          String fee, String from, String to, int slot, String bio) {
        AppUser user = userRepository.save(new AppUser(name, email, encoder.encode(doctorPassword), phone, Role.DOCTOR));
        Doctor d = new Doctor();
        d.setUser(user);
        d.setDepartment(dept);
        d.setSpecialization(spec);
        d.setExperienceYears(exp);
        d.setConsultationFee(new BigDecimal(fee));
        d.setAvailableFrom(LocalTime.parse(from));
        d.setAvailableTo(LocalTime.parse(to));
        d.setSlotMinutes(slot);
        d.setBio(bio);
        return doctorRepository.save(d);
    }

    private void appointment(AppUser patient, Doctor doctor, LocalDate date, String time, String reason,
                             AppointmentStatus status, String notes) {
        Appointment a = new Appointment();
        a.setPatient(patient);
        a.setDoctor(doctor);
        a.setAppointmentDate(date);
        a.setAppointmentTime(LocalTime.parse(time));
        a.setReason(reason);
        a.setStatus(status);
        a.setDoctorNotes(notes);
        appointmentRepository.save(a);
    }

    private static LocalDate nextWorkingDay(LocalDate d) {
        return DayOfWeek.SUNDAY.equals(d.getDayOfWeek()) ? d.plusDays(1) : d;
    }

    private static LocalDate previousWorkingDay(LocalDate d) {
        return DayOfWeek.SUNDAY.equals(d.getDayOfWeek()) ? d.minusDays(1) : d;
    }
}
