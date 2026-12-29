package com.carepoint.backend.service;

import com.carepoint.backend.exception.ApiException;
import com.carepoint.backend.repository.AppointmentRepository;
import com.carepoint.backend.repository.AvailabilityExceptionRepository;
import com.carepoint.backend.repository.AvailabilityRuleRepository;
import com.carepoint.backend.repository.DepartmentRepository;
import com.carepoint.backend.repository.DoctorRepository;
import com.carepoint.backend.repository.LeavePolicyRepository;
import com.carepoint.backend.repository.LeaveRequestRepository;
import com.carepoint.backend.repository.NotificationRepository;
import com.carepoint.backend.repository.PrescriptionRepository;
import com.carepoint.backend.repository.TreatmentRepository;
import com.carepoint.backend.repository.UserRepository;
import com.carepoint.backend.util.DocumentMapper;
import jakarta.validation.constraints.NotBlank;
import org.bson.Document;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class DoctorService {
    private final AppointmentRepository appointmentRepository;
    private final AvailabilityExceptionRepository availabilityExceptionRepository;
    private final AvailabilityRuleRepository availabilityRuleRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final NotificationRepository notificationRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final TreatmentRepository treatmentRepository;
    private final UserRepository userRepository;

    public DoctorService(AppointmentRepository appointmentRepository,
                         AvailabilityExceptionRepository availabilityExceptionRepository,
                         AvailabilityRuleRepository availabilityRuleRepository, DepartmentRepository departmentRepository,
                         DoctorRepository doctorRepository, LeavePolicyRepository leavePolicyRepository,
                         LeaveRequestRepository leaveRequestRepository, NotificationRepository notificationRepository,
                         PrescriptionRepository prescriptionRepository, TreatmentRepository treatmentRepository,
                         UserRepository userRepository) {
        this.appointmentRepository = appointmentRepository;
        this.availabilityExceptionRepository = availabilityExceptionRepository;
        this.availabilityRuleRepository = availabilityRuleRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.leavePolicyRepository = leavePolicyRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.notificationRepository = notificationRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.treatmentRepository = treatmentRepository;
        this.userRepository = userRepository;
    }

    private Document doctor(Authentication auth) {
        Document doctor = doctorRepository.findOne(Query.query(Criteria.where("userId").is(auth.getName())), Document.class);
        if (doctor == null) throw new ApiException(HttpStatus.FORBIDDEN, "DOCTOR_PROFILE_NOT_FOUND", "Doctor profile not found");
        return doctor;
    }

    public List<Map<String, Object>> appointments(Authentication auth) {
        Document doctor = doctor(auth);
        List<Document> list = appointmentRepository.find(Query.query(Criteria.where("doctorId").is(doctor.getString("_id"))).with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("startAt"))), Document.class);
        return list.stream().map(this::enrichAppointment).toList();
    }

    public Map<String, Object> appointment(Authentication auth, String id) {
        Document doctor = doctor(auth);
        Document appointment = appointmentRepository.findById(id, Document.class);
        if (appointment == null || !doctor.getString("_id").equals(appointment.getString("doctorId")))
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Appointment not found");
        return enrichAppointment(appointment);
    }

    public record StatusRequest(@NotBlank String status, String clinicalNotes) {}
    public Map<String, Object> status(Authentication auth, String id, StatusRequest input) {
        Document doctor = doctor(auth);
        Document appointment = appointmentRepository.findById(id, Document.class);
        if (appointment == null || !doctor.getString("_id").equals(appointment.getString("doctorId")))
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Appointment not found");
        if (!Set.of("CONFIRMED","COMPLETED","CANCELLED","NO_SHOW").contains(input.status()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_STATUS", "Invalid appointment status");
        Update update = new Update().set("status", input.status()).set("updatedAt", new Date()).inc("version", 1);
        if (input.clinicalNotes() != null) update.set("clinicalNotes", input.clinicalNotes());
        appointmentRepository.updateFirst(Query.query(Criteria.where("_id").is(id)), update);
        appointment.put("status", input.status());
        if (input.clinicalNotes() != null) appointment.put("clinicalNotes", input.clinicalNotes());
        return enrichAppointment(appointment);
    }

    public Map<String, Object> history(Authentication auth, String patientId) {
        Document doctor = doctor(auth);
        Criteria shared = Criteria.where("patientId").is(patientId).and("doctorId").is(doctor.getString("_id"));
        Document patient = userRepository.findById(patientId, Document.class);
        if (patient == null) throw new ApiException(HttpStatus.NOT_FOUND, "PATIENT_NOT_FOUND", "Patient not found");
        List<Document> appointments = appointmentRepository.find(Query.query(shared), Document.class);
        List<Document> prescriptions = prescriptionRepository.find(Query.query(Criteria.where("patientId").is(patientId).and("doctorId").is(doctor.getString("_id"))), Document.class);
        return Map.of("patient", DocumentMapper.publicUser(patient),
            "appointments", appointments.stream().map(this::enrichAppointment).toList(),
            "prescriptions", DocumentMapper.publicDocuments(prescriptions));
    }

    public List<Map<String, Object>> prescriptions(Authentication auth) {
        Document doctor = doctor(auth);
        return DocumentMapper.publicDocuments(prescriptionRepository.find(Query.query(Criteria.where("doctorId").is(doctor.getString("_id"))).with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("issuedAt"))), Document.class));
    }

    public record PrescriptionRequest(@NotBlank String appointmentId, List<Map<String, Object>> medications,
                                      @NotBlank String instructions, String parentPrescriptionId, String amendmentReason) {}
    public Map<String, Object> issuePrescription(Authentication auth, PrescriptionRequest input) {
        Document doctor = doctor(auth);
        Document appointment = appointmentRepository.findById(input.appointmentId(), Document.class);
        if (appointment == null || !doctor.getString("_id").equals(appointment.getString("doctorId")))
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Appointment not found");
        if (input.medications() == null || input.medications().isEmpty())
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "At least one medication is required");
        int revision = 1;
        if (input.parentPrescriptionId() != null) {
            Document parent = prescriptionRepository.findById(input.parentPrescriptionId(), Document.class);
            if (parent == null) throw new ApiException(HttpStatus.NOT_FOUND, "PRESCRIPTION_NOT_FOUND", "Parent prescription not found");
            if (!input.appointmentId().equals(parent.getString("appointmentId"))
                || !appointment.getString("patientId").equals(parent.getString("patientId"))
                || !doctor.getString("_id").equals(parent.getString("doctorId"))) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRESCRIPTION_AMENDMENT", "Parent prescription does not belong to this appointment");
            }
            revision = parent.getInteger("revision", 1) + 1;
        }
        Document prescription = new Document("_id", "rx_" + UUID.randomUUID())
            .append("appointmentId", input.appointmentId()).append("patientId", appointment.getString("patientId"))
            .append("doctorId", doctor.getString("_id")).append("parentPrescriptionId", input.parentPrescriptionId())
            .append("amendmentReason", input.amendmentReason()).append("medications", input.medications())
            .append("instructions", input.instructions()).append("issuedAt", new Date())
            .append("revision", revision).append("immutable", true);
        prescriptionRepository.insert(prescription);
        Document patient = userRepository.findById(appointment.getString("patientId"), Document.class);
        notificationRepository.insert(new Document("_id", "not_" + UUID.randomUUID()).append("recipientId", appointment.getString("patientId"))
            .append("type", "PRESCRIPTION").append("title", "New prescription available")
            .append("message", "A prescription was issued for your appointment.")
            .append("relatedEntityId", prescription.getString("_id")).append("createdAt", new Date()).append("readAt", null));
        return DocumentMapper.publicDocument(prescription);
    }

    public Map<String, Object> availability(Authentication auth) {
        Document doctor = doctor(auth);
        List<Document> rules = availabilityRuleRepository.find(Query.query(Criteria.where("doctorId").is(doctor.getString("_id"))), Document.class);
        List<Document> exceptions = availabilityExceptionRepository.find(Query.query(Criteria.where("doctorId").is(doctor.getString("_id"))), Document.class);
        return Map.of("rules", DocumentMapper.publicDocuments(rules), "exceptions", DocumentMapper.publicDocuments(exceptions));
    }

    public record AvailabilityRequest(List<Map<String, Object>> rules) {}
    public List<Map<String, Object>> saveAvailability(Authentication auth, AvailabilityRequest input) {
        Document doctor = doctor(auth);
        if (input.rules() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Availability rules are required");
        }
        availabilityRuleRepository.remove(Query.query(Criteria.where("doctorId").is(doctor.getString("_id"))));
        List<Document> saved = new ArrayList<>();
        for (Map<String, Object> rule : input.rules()) {
            Number weekdayValue = (Number) rule.get("weekday");
            int weekday = weekdayValue == null ? -1 : weekdayValue.intValue();
            if (weekday < 0 || weekday > 6) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WEEKDAY", "weekday must be between 0 and 6");
            }
            String startLocal = Objects.toString(rule.get("startLocal"), "");
            String endLocal = Objects.toString(rule.get("endLocal"), "");
            try {
                if (LocalTime.parse(startLocal).isBefore(LocalTime.parse(endLocal))) {
                    // valid range
                } else {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TIME_RANGE", "endLocal must be after startLocal");
                }
            } catch (DateTimeParseException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TIME", "Availability times must use HH:mm");
            }
            int duration = ((Number) rule.getOrDefault("slotDurationMinutes", 30)).intValue();
            if (duration < 15 || duration > 120) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SLOT_DURATION", "Slot duration must be between 15 and 120 minutes");
            }
            Document document = new Document("_id", "rule_" + UUID.randomUUID())
                .append("doctorId", doctor.getString("_id")).append("weekday", weekday)
                .append("startLocal", startLocal).append("endLocal", endLocal)
                .append("timezone", rule.getOrDefault("timezone", "UTC"))
                .append("slotDurationMinutes", duration)
                .append("effectiveFrom", null).append("effectiveTo", null).append("active", rule.getOrDefault("active", true));
            availabilityRuleRepository.insert(document);
            saved.add(document);
        }
        return DocumentMapper.publicDocuments(saved);
    }

    public record ExceptionRequest(@NotBlank String startAt, @NotBlank String endAt, @NotBlank String reason) {}
    public Map<String, Object> addException(Authentication auth, ExceptionRequest input) {
        Document doctor = doctor(auth);
        Date start;
        Date end;
        try {
            start = Date.from(Instant.parse(input.startAt()));
            end = Date.from(Instant.parse(input.endAt()));
        } catch (DateTimeParseException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE", "Availability exception times must be ISO-8601 UTC instants");
        }
        if (!end.after(start)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "endAt must be after startAt");
        }
        Document exception = new Document("_id", "exc_" + UUID.randomUUID()).append("doctorId", doctor.getString("_id"))
            .append("startAt", start).append("endAt", end).append("reason", input.reason()).append("createdAt", new Date());
        availabilityExceptionRepository.insert(exception);
        return DocumentMapper.publicDocument(exception);
    }

    public void removeException(Authentication auth, String id) {
        Document doctor = doctor(auth);
        availabilityExceptionRepository.remove(Query.query(Criteria.where("_id").is(id).and("doctorId").is(doctor.getString("_id"))));
    }

    public Map<String, Object> leave(Authentication auth) {
        Document doctor = doctor(auth);
        List<Document> requests = leaveRequestRepository.find(Query.query(Criteria.where("doctorId").is(doctor.getString("_id"))), Document.class);
        Document policy = leavePolicyRepository.findOne(Query.query(Criteria.where("scope").is("GLOBAL")), Document.class);
        int allowance = policy == null ? 18 : policy.getInteger("allowanceDays", 18);
        int used = requests.stream().filter(r -> "APPROVED".equals(r.getString("status"))).mapToInt(r -> r.getInteger("daysRequested", 0)).sum();
        for (Document request : requests) {
            request.put("affectedAppointmentCount", affectedAppointments(request, doctor.getString("_id")));
            request.put("remainingAllowanceDays", allowance - used);
        }
        return Map.of("requests", DocumentMapper.publicDocuments(requests), "allowanceDays", allowance, "usedDays", used, "remainingDays", allowance - used);
    }

    public record LeaveRequest(@NotBlank String startDate, @NotBlank String endDate, @NotBlank String reason) {}
    public Map<String, Object> submitLeave(Authentication auth, LeaveRequest input) {
        Document doctor = doctor(auth);
        LocalDate start = LocalDate.parse(input.startDate());
        LocalDate end = LocalDate.parse(input.endDate());
        if (end.isBefore(start)) throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "End date must not be before start date");
        int days = (int) ChronoUnit.DAYS.between(start, end) + 1;
        Document policy = leavePolicyRepository.findOne(Query.query(Criteria.where("scope").is("GLOBAL")), Document.class);
        if (policy == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "LEAVE_POLICY_NOT_FOUND", "Global leave policy is not configured");
        }
        int maxConsecutive = policy.getInteger("maxConsecutiveDays", 10);
        int allowance = policy.getInteger("allowanceDays", 18);
        if (days > maxConsecutive) throw new ApiException(HttpStatus.BAD_REQUEST, "MAX_CONSECUTIVE_DAYS", "Leave exceeds policy maximum");
        List<Document> approved = leaveRequestRepository.find(Query.query(Criteria.where("doctorId").is(doctor.getString("_id")).and("status").is("APPROVED")), Document.class);
        int used = approved.stream().mapToInt(r -> r.getInteger("daysRequested", 0)).sum();
        if (used + days > allowance) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ALLOWANCE_EXCEEDED", "Leave request exceeds the remaining annual allowance");
        }
        Date now = new Date();
        Document leave = new Document("_id", "leave_" + UUID.randomUUID()).append("doctorId", doctor.getString("_id"))
            .append("startDate", Date.from(start.atStartOfDay(ZoneOffset.UTC).toInstant()))
            .append("endDate", Date.from(end.atTime(23,59,59).toInstant(ZoneOffset.UTC)))
            .append("daysRequested", days).append("status", "PENDING").append("reason", input.reason())
            .append("reviewedBy", null).append("reviewedAt", null).append("decisionReason", null)
            .append("policyVersion", policy.getInteger("version", 1)).append("createdAt", now).append("updatedAt", now);
        leaveRequestRepository.insert(leave);
        return DocumentMapper.publicDocument(leave);
    }

    public Map<String, Object> cancelLeave(Authentication auth, String id) {
        Document doctor = doctor(auth);
        Document leave = leaveRequestRepository.findById(id, Document.class);
        if (leave == null || !doctor.getString("_id").equals(leave.getString("doctorId")))
            throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Leave request not found");
        if (!Set.of("PENDING","APPROVED").contains(leave.getString("status")))
            throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Leave request cannot be cancelled");
        leaveRequestRepository.updateFirst(Query.query(Criteria.where("_id").is(id)), new Update().set("status","CANCELLED").set("updatedAt",new Date()));
        leave.put("status", "CANCELLED");
        return DocumentMapper.publicDocument(leave);
    }

    private int affectedAppointments(Document leave, String doctorId) {
        Date start = leave.get("startDate", Date.class);
        Date end = leave.get("endDate", Date.class);
        long count = appointmentRepository.count(Query.query(Criteria.where("doctorId").is(doctorId).and("startAt").gte(start).lte(end).and("status").is("CONFIRMED")));
        return (int) Math.min(count, Integer.MAX_VALUE);
    }

    private Map<String, Object> enrichAppointment(Document appointment) {
        Document patient = userRepository.findById(appointment.getString("patientId"), Document.class);
        Document doctor = doctorRepository.findById(appointment.getString("doctorId"), Document.class);
        Document department = departmentRepository.findById(appointment.getString("departmentId"), Document.class);
        appointment.put("patientName", patient == null ? null : ((Document) patient.get("profile")).getString("fullName"));
        appointment.put("doctorName", doctor == null ? null : ((Document) userRepository.findById(doctor.getString("userId"), Document.class).get("profile")).getString("fullName"));
        appointment.put("departmentName", department == null ? null : department.getString("name"));
        if (appointment.get("treatmentId") != null) {
            Document treatment = treatmentRepository.findById(appointment.getString("treatmentId"), Document.class);
            appointment.put("treatmentName", treatment == null ? null : treatment.getString("name"));
        }
        return DocumentMapper.publicDocument(appointment);
    }
}
