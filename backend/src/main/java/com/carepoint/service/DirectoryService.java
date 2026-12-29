package com.carepoint.backend.service;

import com.carepoint.backend.exception.ApiException;
import com.carepoint.backend.repository.AppointmentSlotRepository;
import com.carepoint.backend.repository.DepartmentRepository;
import com.carepoint.backend.repository.DoctorRepository;
import com.carepoint.backend.repository.TreatmentRepository;
import com.carepoint.backend.repository.UserRepository;
import com.carepoint.backend.util.DocumentMapper;
import org.bson.Document;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class DirectoryService {
    private final AppointmentSlotRepository appointmentSlotRepository;
    private final DepartmentRepository departmentRepository;
    private final DoctorRepository doctorRepository;
    private final TreatmentRepository treatmentRepository;
    private final UserRepository userRepository;

    public DirectoryService(AppointmentSlotRepository appointmentSlotRepository,
                            DepartmentRepository departmentRepository, DoctorRepository doctorRepository,
                            TreatmentRepository treatmentRepository, UserRepository userRepository) {
        this.appointmentSlotRepository = appointmentSlotRepository;
        this.departmentRepository = departmentRepository;
        this.doctorRepository = doctorRepository;
        this.treatmentRepository = treatmentRepository;
        this.userRepository = userRepository;
    }

    public List<Map<String, Object>> departments(boolean includeInactive) {
        Query query = includeInactive ? new Query() : Query.query(Criteria.where("active").is(true));
        return DocumentMapper.publicDocuments(departmentRepository.find(query, Document.class));
    }

    public List<Map<String, Object>> treatments(String departmentId) {
        Criteria criteria = Criteria.where("active").is(true);
        if (departmentId != null) criteria.and("departmentId").is(departmentId);
        List<Document> treatments = treatmentRepository.find(Query.query(criteria), Document.class);
        for (Document treatment : treatments) {
            Document department = departmentRepository.findById(treatment.getString("departmentId"), Document.class);
            treatment.put("departmentName", department == null ? null : department.getString("name"));
        }
        return DocumentMapper.publicDocuments(treatments);
    }

    public List<Map<String, Object>> doctors(String search, String departmentId, boolean includeInactive) {
        Criteria criteria = new Criteria();
        if (!includeInactive) criteria.and("active").is(true);
        if (departmentId != null) criteria.and("departmentId").is(departmentId);
        Query query = Query.query(criteria);
        List<Document> doctors = doctorRepository.find(query, Document.class);
        List<Map<String, Object>> result = new ArrayList<>();
        String needle = search == null ? null : search.toLowerCase();
        for (Document doctor : doctors) {
            Document user = userRepository.findById(doctor.getString("userId"), Document.class);
            Document department = departmentRepository.findById(doctor.getString("departmentId"), Document.class);
            String fullName = user == null ? null : ((Document) user.get("profile")).getString("fullName");
            if (needle != null && !(fullName != null && fullName.toLowerCase().contains(needle))
                && !(doctor.getString("speciality").toLowerCase().contains(needle))) continue;
            doctor.put("fullName", fullName);
            doctor.put("email", user == null ? null : user.getString("email"));
            doctor.put("departmentName", department == null ? null : department.getString("name"));
            result.add(DocumentMapper.publicDocument(doctor));
        }
        return result;
    }

    public Map<String, Object> doctor(String doctorId) {
        Document doctor = doctorRepository.findById(doctorId, Document.class);
        if (doctor == null) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Doctor not found");
        Document user = userRepository.findById(doctor.getString("userId"), Document.class);
        Document department = departmentRepository.findById(doctor.getString("departmentId"), Document.class);
        doctor.put("fullName", user == null ? null : ((Document) user.get("profile")).getString("fullName"));
        doctor.put("email", user == null ? null : user.getString("email"));
        doctor.put("departmentName", department == null ? null : department.getString("name"));
        return DocumentMapper.publicDocument(doctor);
    }

    public List<Map<String, Object>> slots(String doctorId, String date) {
        Criteria criteria = Criteria.where("doctorId").is(doctorId);
        if (date != null) {
            java.time.LocalDate day = java.time.LocalDate.parse(date);
            java.time.Instant start = day.atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
            criteria.and("startAt").gte(Date.from(start)).lt(Date.from(start.plus(java.time.Duration.ofDays(1))));
        }
        return DocumentMapper.publicDocuments(appointmentSlotRepository.find(Query.query(criteria).with(org.springframework.data.domain.Sort.by("startAt").ascending()), Document.class));
    }
}
