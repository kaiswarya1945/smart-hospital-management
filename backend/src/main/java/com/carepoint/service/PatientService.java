package com.carepoint.backend.service;

import com.carepoint.backend.exception.ApiException;
import com.carepoint.backend.repository.AppointmentSlotRepository;
import com.carepoint.backend.repository.AppointmentRepository;
import com.carepoint.backend.repository.AuditEventRepository;
import com.carepoint.backend.repository.DepartmentRepository;
import com.carepoint.backend.repository.DoctorRepository;
import com.carepoint.backend.repository.InvoiceRepository;
import com.carepoint.backend.repository.NotificationRepository;
import com.carepoint.backend.repository.PaymentRepository;
import com.carepoint.backend.repository.PrescriptionRepository;
import com.carepoint.backend.repository.UserRepository;
import com.carepoint.backend.util.DocumentMapper;
import jakarta.validation.constraints.NotBlank;
import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class PatientService {
    private final AppointmentSlotRepository appointmentSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditEventRepository auditEventRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final InvoiceRepository invoiceRepository;
    private final NotificationRepository notificationRepository;
    private final PaymentRepository paymentRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final UserRepository userRepository;

    public PatientService(AppointmentSlotRepository appointmentSlotRepository,
                          AppointmentRepository appointmentRepository, AuditEventRepository auditEventRepository,
                          DepartmentRepository departmentRepository, DoctorRepository doctorRepository,
                          InvoiceRepository invoiceRepository, NotificationRepository notificationRepository,
                          PaymentRepository paymentRepository, PrescriptionRepository prescriptionRepository,
                          UserRepository userRepository) {
        this.appointmentSlotRepository = appointmentSlotRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditEventRepository = auditEventRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.invoiceRepository = invoiceRepository;
        this.notificationRepository = notificationRepository;
        this.paymentRepository = paymentRepository;
        this.prescriptionRepository = prescriptionRepository;
        this.userRepository = userRepository;
    }

    public Map<String, Object> myProfile(Authentication authentication) {
        return DocumentMapper.publicUser(requireUser(authentication));
    }

    public record ProfilePatch(String fullName, String phone, String dateOfBirth, String gender,
                               String bloodGroup, List<String> allergies, String emergencyContact, String address) {}

    public Map<String, Object> updateProfile(Authentication authentication, ProfilePatch patch) {
        Update update = new Update();
        if (patch.fullName() != null) update.set("profile.fullName", patch.fullName());
        if (patch.phone() != null) update.set("profile.phone", patch.phone());
        if (patch.dateOfBirth() != null) update.set("profile.dateOfBirth", patch.dateOfBirth());
        if (patch.gender() != null) update.set("profile.gender", patch.gender());
        if (patch.bloodGroup() != null) update.set("profile.bloodGroup", patch.bloodGroup());
        if (patch.allergies() != null) update.set("profile.allergies", patch.allergies());
        if (patch.emergencyContact() != null) update.set("profile.emergencyContact", patch.emergencyContact());
        if (patch.address() != null) update.set("profile.address", patch.address());
        update.set("updatedAt", new Date());
        Document user = userRepository.findAndModify(Query.query(Criteria.where("_id").is(authentication.getName())),
            update, FindAndModifyOptions.options().returnNew(true), Document.class);
        return DocumentMapper.publicUser(user);
    }

    public record BookRequest(@NotBlank String doctorId, @NotBlank String slotId, String treatmentId, @NotBlank String reason) {}

    
    @Transactional
    public Map<String, Object> book(Authentication authentication, BookRequest input) {
        Document slot = appointmentSlotRepository.findAndModify(
            Query.query(Criteria.where("_id").is(input.slotId()).and("doctorId").is(input.doctorId()).and("state").is("AVAILABLE")),
            new Update().set("state", "RESERVED"),
            FindAndModifyOptions.options().returnNew(true), Document.class);
        if (slot == null) throw new ApiException(HttpStatus.CONFLICT, "SLOT_UNAVAILABLE", "This appointment slot is no longer available");
        Document doctor = doctorRepository.findById(input.doctorId(), Document.class);
        if (doctor == null) throw new ApiException(HttpStatus.NOT_FOUND, "DOCTOR_NOT_FOUND", "Doctor not found");
        Date now = new Date();
        String appointmentId = "appt_" + UUID.randomUUID();
        Document appointment = new Document("_id", appointmentId)
            .append("patientId", authentication.getName()).append("doctorId", input.doctorId())
            .append("departmentId", doctor.getString("departmentId")).append("treatmentId", input.treatmentId())
            .append("slotId", input.slotId()).append("startAt", slot.get("startAt")).append("endAt", slot.get("endAt"))
            .append("status", "CONFIRMED").append("reason", input.reason()).append("clinicalNotes", null)
            .append("rescheduleHistory", List.of()).append("createdAt", now).append("updatedAt", now).append("version", 1);
        appointmentRepository.insert(appointment);
        appointmentSlotRepository.updateFirst(Query.query(Criteria.where("_id").is(input.slotId())),
            new Update().set("appointmentId", appointmentId));
        int amount = doctor.getInteger("consultationFeeMinor", 0);
        Document invoice = new Document("_id", "inv_" + UUID.randomUUID())
            .append("patientId", authentication.getName()).append("appointmentId", appointmentId)
            .append("description", "Consultation — " + doctorName(doctor)).append("amountMinor", amount)
            .append("currency", doctor.getString("currency")).append("status", "DUE")
            .append("issuedAt", now).append("paidAt", null);
        invoiceRepository.insert(invoice);
        audit(authentication, "APPOINTMENT_BOOKED", "APPOINTMENT", appointmentId, "Booked an appointment.");
        notify(authentication.getName(), "BOOKING", "Appointment confirmed", "Your appointment has been confirmed.", appointmentId);
        return withAppointmentNames(appointment);
    }

    public List<Map<String, Object>> myAppointments(Authentication authentication) {
        List<Document> appointments = appointmentRepository.find(Query.query(Criteria.where("patientId").is(authentication.getName())).with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("startAt"))), Document.class);
        return appointments.stream().map(this::withAppointmentNames).toList();
    }

    public Map<String, Object> cancel(Authentication authentication, String id) {
        Document appointment = appointmentRepository.findById(id, Document.class);
        if (appointment == null) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Appointment not found");
        if (!authentication.getName().equals(appointment.getString("patientId"))) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You cannot cancel another patient's appointment");
        if (!"CONFIRMED".equals(appointment.getString("status"))) throw new ApiException(HttpStatus.CONFLICT, "INVALID_STATE", "Appointment cannot be cancelled");
        appointmentRepository.updateFirst(Query.query(Criteria.where("_id").is(id)),
            new Update().set("status", "CANCELLED").set("updatedAt", new Date()).inc("version", 1));
        appointmentSlotRepository.updateFirst(Query.query(Criteria.where("_id").is(appointment.getString("slotId"))),
            new Update().set("state", "AVAILABLE").set("appointmentId", null));
        appointment.put("status", "CANCELLED");
        audit(authentication, "APPOINTMENT_CANCELLED", "APPOINTMENT", id, "Cancelled an appointment.");
        notify(authentication.getName(), "CANCELLATION", "Appointment cancelled", "Your appointment was cancelled.", id);
        return withAppointmentNames(appointment);
    }

    public List<Map<String, Object>> prescriptions(Authentication authentication) {
        return DocumentMapper.publicDocuments(prescriptionRepository.find(Query.query(Criteria.where("patientId").is(authentication.getName())).with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("issuedAt"))), Document.class));
    }

    public List<Map<String, Object>> invoices(Authentication authentication) {
        return DocumentMapper.publicDocuments(invoiceRepository.find(Query.query(Criteria.where("patientId").is(authentication.getName())).with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("issuedAt"))), Document.class));
    }

    public List<Map<String, Object>> payments(Authentication authentication) {
        return DocumentMapper.publicDocuments(paymentRepository.find(Query.query(Criteria.where("patientId").is(authentication.getName())).with(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Order.desc("createdAt"))), Document.class));
    }

    public record CheckoutRequest(@NotBlank String method, @NotBlank String idempotencyKey) {}
    @Transactional
    public Map<String, Object> checkout(Authentication authentication, String invoiceId, CheckoutRequest input) {
        if (!Set.of("SANDBOX_CARD", "SANDBOX_BANK", "SIMULATED").contains(input.method())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAYMENT_METHOD", "Invalid sandbox payment method");
        }
        Document invoice = invoiceRepository.findById(invoiceId, Document.class);
        if (invoice == null) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Invoice not found");
        if (!authentication.getName().equals(invoice.getString("patientId"))) throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You cannot pay another patient's invoice");
        Document existing = paymentRepository.findOne(Query.query(Criteria.where("providerRef").is(input.idempotencyKey())), Document.class);
        if (existing != null) {
            return Map.of("invoice", DocumentMapper.publicDocument(invoice),
                "payment", DocumentMapper.publicDocument(existing));
        }
        if ("PAID".equals(invoice.getString("status"))) throw new ApiException(HttpStatus.CONFLICT, "INVOICE_PAID", "Invoice is already paid");
        Date now = new Date();
        Document payment = new Document("_id", "pay_" + UUID.randomUUID())
            .append("invoiceId", invoiceId).append("patientId", authentication.getName())
            .append("providerRef", input.idempotencyKey()).append("method", input.method())
            .append("status", "SUCCEEDED").append("amountMinor", invoice.get("amountMinor"))
            .append("currency", invoice.getString("currency")).append("createdAt", now);
        try {
            paymentRepository.insert(payment);
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_IN_PROGRESS", "Payment idempotency key was already used");
        }
        invoiceRepository.updateFirst(Query.query(Criteria.where("_id").is(invoiceId)),
            new Update().set("status", "PAID").set("paidAt", now));
        invoice.put("status", "PAID");
        invoice.put("paidAt", now);
        notify(authentication.getName(), "BILLING", "Payment received", "Payment for your invoice was successful.", invoiceId);
        audit(authentication, "INVOICE_PAID", "INVOICE", invoiceId, "Processed a sandbox payment.");
        return Map.of("invoice", DocumentMapper.publicDocument(invoice), "payment", DocumentMapper.publicDocument(payment));
    }

    private Document requireUser(Authentication authentication) {
        Document user = userRepository.findById(authentication.getName(), Document.class);
        if (user == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Account not found");
        return user;
    }

    private Map<String, Object> withAppointmentNames(Document appointment) {
        Document patient = userRepository.findById(appointment.getString("patientId"), Document.class);
        Document doctor = doctorRepository.findById(appointment.getString("doctorId"), Document.class);
        Document department = departmentRepository.findById(appointment.getString("departmentId"), Document.class);
        appointment.put("patientName", patient == null ? null : ((Document) patient.get("profile")).getString("fullName"));
        appointment.put("doctorName", doctorName(doctor));
        appointment.put("departmentName", department == null ? null : department.getString("name"));
        return DocumentMapper.publicDocument(appointment);
    }

    private String doctorName(Document doctor) {
        if (doctor == null) return null;
        Document user = userRepository.findById(doctor.getString("userId"), Document.class);
        return user == null ? null : ((Document) user.get("profile")).getString("fullName");
    }

    private void audit(Authentication authentication, String action, String type, String id, String summary) {
        Date now = new Date();
        Document event = new Document("_id", "aud_" + UUID.randomUUID()).append("actorId", authentication.getName())
            .append("actorRole", actorRole(authentication)).append("action", action).append("entityType", type)
            .append("entityId", id).append("at", now).append("summary", summary);
        auditEventRepository.insert(event);
    }

    private String actorRole(Authentication authentication) {
        return authentication.getAuthorities().stream().findFirst()
            .map(a -> a.getAuthority().replace("ROLE_", "")).orElse("SYSTEM");
    }

    private void notify(String recipientId, String type, String title, String message, String entityId) {
        notificationRepository.insert(new Document("_id", "not_" + UUID.randomUUID()).append("recipientId", recipientId)
            .append("type", type).append("title", title).append("message", message)
            .append("relatedEntityId", entityId).append("createdAt", new Date()).append("readAt", null));
    }
}
