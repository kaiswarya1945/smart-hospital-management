package com.carepoint.backend.service;

import com.carepoint.backend.exception.ApiException;
import com.carepoint.backend.repository.AppointmentSlotRepository;
import com.carepoint.backend.repository.AppointmentRepository;
import com.carepoint.backend.repository.AuditEventRepository;
import com.carepoint.backend.repository.DepartmentRepository;
import com.carepoint.backend.repository.DoctorRepository;
import com.carepoint.backend.repository.LeavePolicyRepository;
import com.carepoint.backend.repository.LeaveRequestRepository;
import com.carepoint.backend.repository.NotificationRepository;
import com.carepoint.backend.repository.UserRepository;
import com.carepoint.backend.util.DocumentMapper;
import jakarta.validation.constraints.*;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.time.format.DateTimeParseException;

@Service
public class AdminService {
    private final AppointmentSlotRepository appointmentSlotRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditEventRepository auditEventRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final LeavePolicyRepository leavePolicyRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminService(AppointmentSlotRepository appointmentSlotRepository,
                        AppointmentRepository appointmentRepository, AuditEventRepository auditEventRepository,
                        DepartmentRepository departmentRepository, DoctorRepository doctorRepository,
                        LeavePolicyRepository leavePolicyRepository, LeaveRequestRepository leaveRequestRepository,
                        NotificationRepository notificationRepository, UserRepository userRepository,
                        PasswordEncoder passwordEncoder) {
        this.appointmentSlotRepository = appointmentSlotRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditEventRepository = auditEventRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.leavePolicyRepository = leavePolicyRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public record CreateDoctor(@NotBlank String fullName, @Email @NotBlank String email, @NotBlank String departmentId,
                               @NotBlank String speciality, String qualifications, @Min(0) int experienceYears, String bio,
                               @NotBlank String licenceRef, @Min(0) int consultationFeeMinor, @Pattern(regexp="[A-Z]{3}") String currency) {}

    public Map<String, Object> createDoctor(CreateDoctor input) {
        if (userRepository.exists(Query.query(Criteria.where("email").is(input.email().toLowerCase()))))
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "Email already exists");
        if (doctorRepository.exists(Query.query(Criteria.where("licenceRef").is(input.licenceRef()))))
            throw new ApiException(HttpStatus.CONFLICT, "LICENCE_EXISTS", "Licence reference already exists");
        if (!departmentRepository.exists(Query.query(Criteria.where("_id").is(input.departmentId()))))
            throw new ApiException(HttpStatus.NOT_FOUND, "DEPARTMENT_NOT_FOUND", "Department not found");
        Date now = new Date();
        String userId = "usr_" + UUID.randomUUID();
        Document user = new Document("_id", userId).append("email", input.email().toLowerCase())
            .append("passwordHash", passwordEncoder.encode("demo1234")).append("role","DOCTOR").append("status","ACTIVE")
            .append("profile", new Document("fullName",input.fullName()).append("phone",null).append("dateOfBirth",null)
                .append("gender",null).append("bloodGroup",null).append("allergies",List.of())
                .append("emergencyContact",null).append("address",null))
            .append("mustChangePassword",true).append("createdAt",now).append("updatedAt",now).append("version",1);
        userRepository.insert(user);
        Document doctor = new Document("_id","doc_"+UUID.randomUUID()).append("userId",userId)
            .append("departmentId",input.departmentId()).append("speciality",input.speciality())
            .append("qualifications",input.qualifications()).append("experienceYears",input.experienceYears())
            .append("bio",input.bio()).append("licenceRef",input.licenceRef())
            .append("consultationFeeMinor",input.consultationFeeMinor()).append("currency",input.currency())
            .append("active",true).append("createdAt",now).append("updatedAt",now).append("version",1);
        doctorRepository.insert(doctor);
        Document department = departmentRepository.findById(input.departmentId(), Document.class);
        doctor.put("fullName", input.fullName());
        doctor.put("email", input.email().toLowerCase());
        doctor.put("departmentName", department == null ? null : department.getString("name"));
        return DocumentMapper.publicDocument(doctor);
    }

    public Map<String, Object> updateDoctor(String id, Map<String,Object> patch) {
        Update update = new Update();
        for (String key : List.of("departmentId","speciality","qualifications","bio","licenceRef","currency")) {
            if (patch.containsKey(key)) update.set(key, patch.get(key));
        }
        if (patch.containsKey("experienceYears")) update.set("experienceYears", ((Number)patch.get("experienceYears")).intValue());
        if (patch.containsKey("consultationFeeMinor")) update.set("consultationFeeMinor", ((Number)patch.get("consultationFeeMinor")).intValue());
        if (patch.containsKey("active")) update.set("active", patch.get("active"));
        update.set("updatedAt", new Date());
        Document doctor = doctorRepository.findAndModify(Query.query(Criteria.where("_id").is(id)), update,
            FindAndModifyOptions.options().returnNew(true), Document.class);
        if (doctor == null) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Doctor not found");
        return enrichDoctor(doctor);
    }

    public record DepartmentRequest(@NotBlank String name, String description) {}
    public Map<String, Object> createDepartment(DepartmentRequest input) {
        String slug = input.name().toLowerCase().replaceAll("[^a-z0-9]+","-").replaceAll("^-|-$","");
        if (departmentRepository.exists(Query.query(Criteria.where("slug").is(slug))))
            throw new ApiException(HttpStatus.CONFLICT, "SLUG_EXISTS", "Department already exists");
        Date now = new Date();
        Document department = new Document("_id","dept_"+UUID.randomUUID()).append("name",input.name())
            .append("slug",slug).append("description",input.description() == null ? "" : input.description())
            .append("headDoctorId",null).append("active",true).append("createdAt",now).append("updatedAt",now);
        departmentRepository.insert(department);
        return DocumentMapper.publicDocument(department);
    }

    public Map<String, Object> updateDepartment(String id, Map<String,Object> patch) {
        Update update = new Update();
        if (patch.containsKey("name")) update.set("name", patch.get("name"));
        if (patch.containsKey("description")) update.set("description", patch.get("description"));
        if (patch.containsKey("headDoctorId")) update.set("headDoctorId", patch.get("headDoctorId"));
        if (patch.containsKey("active")) update.set("active", patch.get("active"));
        update.set("updatedAt", new Date());
        Document department = departmentRepository.findAndModify(Query.query(Criteria.where("_id").is(id)), update,
            FindAndModifyOptions.options().returnNew(true), Document.class);
        if (department == null) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Department not found");
        return DocumentMapper.publicDocument(department);
    }

    public List<Map<String,Object>> appointments(String status, String departmentId, String doctorId) {
        Criteria criteria = new Criteria();
        if (status != null) criteria.and("status").is(status);
        if (departmentId != null) criteria.and("departmentId").is(departmentId);
        if (doctorId != null) criteria.and("doctorId").is(doctorId);
        return appointmentRepository.find(Query.query(criteria).with(Sort.by(Sort.Order.desc("startAt"))), Document.class)
            .stream().map(this::enrichAppointment).toList();
    }

    public record RescheduleRequest(@NotBlank String newSlotId, @NotBlank String reason) {}
    @Transactional
    public Map<String,Object> reschedule(Authentication auth, String appointmentId, RescheduleRequest input) {
        Document appointment = appointmentRepository.findById(appointmentId, Document.class);
        if (appointment == null) throw new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Appointment not found");
        Document oldSlot = appointmentSlotRepository.findById(appointment.getString("slotId"), Document.class);
        Document newSlot = appointmentSlotRepository.findAndModify(Query.query(Criteria.where("_id").is(input.newSlotId())
                .and("doctorId").is(appointment.getString("doctorId")).and("state").is("AVAILABLE")),
            new Update().set("state","RESERVED").set("appointmentId",appointmentId),
            FindAndModifyOptions.options().returnNew(true), Document.class);
        if (newSlot == null) throw new ApiException(HttpStatus.CONFLICT,"SLOT_UNAVAILABLE","Slot unavailable");
        List<Document> history = new ArrayList<>(appointment.getList("rescheduleHistory", Document.class, List.of()));
        history.add(new Document("fromSlotId",appointment.getString("slotId")).append("toSlotId",input.newSlotId())
            .append("fromStartAt",appointment.get("startAt")).append("toStartAt",newSlot.get("startAt"))
            .append("changedBy",auth.getName()).append("changedAt",new Date()).append("reason",input.reason()));
        appointmentRepository.updateFirst(Query.query(Criteria.where("_id").is(appointmentId)),
            new Update().set("slotId",input.newSlotId()).set("startAt",newSlot.get("startAt")).set("endAt",newSlot.get("endAt"))
                .set("rescheduleHistory",history).set("updatedAt",new Date()).inc("version",1));
        if (oldSlot != null) appointmentSlotRepository.updateFirst(Query.query(Criteria.where("_id").is(oldSlot.getString("_id"))),
            new Update().set("state","AVAILABLE").set("appointmentId",null));
        appointment.put("slotId",input.newSlotId()); appointment.put("startAt",newSlot.get("startAt")); appointment.put("endAt",newSlot.get("endAt")); appointment.put("rescheduleHistory",history);
        audit(auth,"APPOINTMENT_RESCHEDULED","APPOINTMENT",appointmentId,"Rescheduled an appointment.");
        return enrichAppointment(appointment);
    }

    public List<Map<String,Object>> leave(String status) {
        Query query = status == null ? new Query() : Query.query(Criteria.where("status").is(status));
        List<Document> leave = leaveRequestRepository.find(query.with(Sort.by(Sort.Order.desc("createdAt"))), Document.class);
        for (Document request : leave) {
            Document doctor = doctorRepository.findById(request.getString("doctorId"), Document.class);
            Document department = doctor == null ? null : departmentRepository.findById(doctor.getString("departmentId"),Document.class);
            Document user = doctor == null ? null : userRepository.findById(doctor.getString("userId"),Document.class);
            request.put("doctorName", user == null ? null : ((Document)user.get("profile")).getString("fullName"));
            request.put("departmentName", department == null ? null : department.getString("name"));
        }
        return DocumentMapper.publicDocuments(leave);
    }

    public record DecisionRequest(@NotBlank String decision, @NotBlank String reason) {}
    public Map<String,Object> decideLeave(Authentication auth, String leaveId, DecisionRequest input) {
        if (!Set.of("APPROVED","REJECTED").contains(input.decision()))
            throw new ApiException(HttpStatus.BAD_REQUEST,"INVALID_DECISION","Decision must be APPROVED or REJECTED");
        Document leave = leaveRequestRepository.findById(leaveId, Document.class);
        if (leave == null) throw new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Leave request not found");
        if (!"PENDING".equals(leave.getString("status"))) throw new ApiException(HttpStatus.CONFLICT,"INVALID_STATE","Leave request already decided");
        leaveRequestRepository.updateFirst(Query.query(Criteria.where("_id").is(leaveId)), new Update()
            .set("status",input.decision()).set("reviewedBy",auth.getName()).set("reviewedAt",new Date())
            .set("decisionReason",input.reason()).set("updatedAt",new Date()));
        leave.put("status",input.decision()); leave.put("reviewedBy",auth.getName()); leave.put("reviewedAt",new Date()); leave.put("decisionReason",input.reason());
        Document doctor=doctorRepository.findById(leave.getString("doctorId"),Document.class);
        String recipientId=doctor==null?leave.getString("doctorId"):doctor.getString("userId");
        notificationRepository.insert(new Document("_id","not_"+UUID.randomUUID()).append("recipientId",recipientId)
            .append("type","LEAVE_DECISION").append("title","Leave request "+input.decision().toLowerCase())
            .append("message","Your leave request was "+input.decision().toLowerCase()+".").append("relatedEntityId",leaveId)
            .append("createdAt",new Date()).append("readAt",null));
        audit(auth,"LEAVE_"+input.decision(),"LEAVE_REQUEST",leaveId,"Made a leave decision.");
        return DocumentMapper.publicDocument(leave);
    }

    public Map<String,Object> analytics(String fromDate, String toDate, String departmentId, String doctorId) {
        Criteria criteria = new Criteria();
        if (fromDate != null) {
            try {
                Date from = Date.from(java.time.LocalDate.parse(fromDate).atStartOfDay(java.time.ZoneOffset.UTC).toInstant());
                criteria.and("startAt").gte(from);
            } catch (DateTimeParseException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FROM_DATE", "fromDate must be YYYY-MM-DD");
            }
        }
        if (toDate != null) {
            try {
                Date to = Date.from(java.time.LocalDate.parse(toDate).atTime(java.time.LocalTime.MAX).atZone(java.time.ZoneOffset.UTC).toInstant());
                criteria.and("startAt").lte(to);
            } catch (DateTimeParseException ex) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TO_DATE", "toDate must be YYYY-MM-DD");
            }
        }
        if (departmentId != null) criteria.and("departmentId").is(departmentId);
        if (doctorId != null) criteria.and("doctorId").is(doctorId);
        List<Document> appointments = appointmentRepository.find(Query.query(criteria), Document.class);
        int confirmed=0,completed=0,cancelled=0,noShow=0;
        Map<String,Integer> departments=new LinkedHashMap<>(), doctors=new LinkedHashMap<>(), days=new LinkedHashMap<>();
        for (Document appt: appointments) {
            switch(appt.getString("status")) { case "CONFIRMED" -> confirmed++; case "COMPLETED"->completed++; case "CANCELLED"->cancelled++; case "NO_SHOW"->noShow++; }
            departments.merge(appt.getString("departmentId"),1,Integer::sum);
            doctors.merge(appt.getString("doctorId"),1,Integer::sum);
            String day = appt.getDate("startAt").toInstant().atZone(java.time.ZoneOffset.UTC).toLocalDate().toString();
            days.merge(day,1,Integer::sum);
        }
        List<Map<String,Object>> byDepartment=new ArrayList<>();
        departments.forEach((id,count)->{Document d=departmentRepository.findById(id,Document.class); byDepartment.add(Map.of("departmentId",id,"departmentName",d==null?"":d.getString("name"),"count",count));});
        List<Map<String,Object>> byDoctor=new ArrayList<>();
        doctors.forEach((id,count)->{Document d=doctorRepository.findById(id,Document.class); Document u=d==null?null:userRepository.findById(d.getString("userId"),Document.class); Document dep=d==null?null:departmentRepository.findById(d.getString("departmentId"),Document.class); byDoctor.add(Map.of("doctorId",id,"doctorName",u==null?"":((Document)u.get("profile")).getString("fullName"),"departmentName",dep==null?"":dep.getString("name"),"count",count));});
        List<Map<String,Object>> byDay=new ArrayList<>();
        days.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e->byDay.add(Map.of("date",e.getKey(),"count",e.getValue())));
        return Map.of("totalVisits",appointments.size(),"confirmedCount",confirmed,"completedCount",completed,"cancelledCount",cancelled,"noShowCount",noShow,"byDepartment",byDepartment,"byDoctor",byDoctor,"byDay",byDay);
    }

    public Map<String,Object> auditEvents(int page, int size) {
        List<Document> items=auditEventRepository.find(Query.query(new Criteria()).with(Sort.by(Sort.Order.desc("at"))).skip((long)page*size).limit(size),Document.class);
        long total=auditEventRepository.count(new Query());
        return Map.of("items",DocumentMapper.publicDocuments(items),"total",total,"page",page,"size",size);
    }

    public Map<String,Object> leavePolicy() {
        Document policy=leavePolicyRepository.findOne(Query.query(Criteria.where("scope").is("GLOBAL")),Document.class);
        if(policy==null) throw new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Leave policy not found");
        return DocumentMapper.publicDocument(policy);
    }

    public record PolicyRequest(int allowanceDays, @NotBlank String period, boolean requireConflictResolution, int maxConsecutiveDays) {}
    public Map<String,Object> updatePolicy(Authentication auth, PolicyRequest input) {
        Document policy=leavePolicyRepository.findOne(Query.query(Criteria.where("scope").is("GLOBAL")),Document.class);
        if(policy==null) throw new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Leave policy not found");
        int version=policy.getInteger("version",1)+1;
        Update update=new Update().set("allowanceDays",input.allowanceDays()).set("period",input.period())
            .set("requireConflictResolution",input.requireConflictResolution()).set("maxConsecutiveDays",input.maxConsecutiveDays())
            .set("version",version).set("updatedBy",auth.getName()).set("updatedAt",new Date());
        Document result=leavePolicyRepository.findAndModify(Query.query(Criteria.where("_id").is(policy.getString("_id"))),update,
            FindAndModifyOptions.options().returnNew(true),Document.class);
        return DocumentMapper.publicDocument(result);
    }

    private Map<String,Object> enrichDoctor(Document doctor) {
        Document user=userRepository.findById(doctor.getString("userId"),Document.class);
        Document department=departmentRepository.findById(doctor.getString("departmentId"),Document.class);
        doctor.put("fullName",user==null?null:((Document)user.get("profile")).getString("fullName"));
        doctor.put("email",user==null?null:user.getString("email"));
        doctor.put("departmentName",department==null?null:department.getString("name"));
        return DocumentMapper.publicDocument(doctor);
    }

    private Map<String,Object> enrichAppointment(Document appointment) {
        Document patient=userRepository.findById(appointment.getString("patientId"),Document.class);
        Document doctor=doctorRepository.findById(appointment.getString("doctorId"),Document.class);
        Document department=departmentRepository.findById(appointment.getString("departmentId"),Document.class);
        Document doctorUser=doctor==null?null:userRepository.findById(doctor.getString("userId"),Document.class);
        appointment.put("patientName",patient==null?null:((Document)patient.get("profile")).getString("fullName"));
        appointment.put("doctorName",doctorUser==null?null:((Document)doctorUser.get("profile")).getString("fullName"));
        appointment.put("departmentName",department==null?null:department.getString("name"));
        return DocumentMapper.publicDocument(appointment);
    }

    private void audit(Authentication auth,String action,String type,String id,String summary) {
        auditEventRepository.insert(new Document("_id","aud_"+UUID.randomUUID()).append("actorId",auth.getName())
            .append("actorRole","SUPER_ADMIN").append("action",action).append("entityType",type).append("entityId",id)
            .append("at",new Date()).append("summary",summary));
    }
}
