package com.carepoint.backend.controller;

import com.carepoint.backend.service.DoctorService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class DoctorController {
    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping("/doctor/appointments")
    public List<Map<String, Object>> appointments(Authentication auth) {
        return doctorService.appointments(auth);
    }

    @GetMapping("/doctor/appointments/{id}")
    public Map<String, Object> appointment(Authentication auth, @PathVariable String id) {
        return doctorService.appointment(auth, id);
    }

    @PatchMapping("/doctor/appointments/{id}/status")
    public Map<String, Object> status(Authentication auth, @PathVariable String id,
                                      @RequestBody DoctorService.StatusRequest input) {
        return doctorService.status(auth, id, input);
    }

    @GetMapping("/doctor/patients/{patientId}/history")
    public Map<String, Object> history(Authentication auth, @PathVariable String patientId) {
        return doctorService.history(auth, patientId);
    }

    @GetMapping("/doctor/prescriptions")
    public List<Map<String, Object>> prescriptions(Authentication auth) {
        return doctorService.prescriptions(auth);
    }

    @PostMapping("/prescriptions")
    public Map<String, Object> issuePrescription(Authentication auth,
                                                  @RequestBody DoctorService.PrescriptionRequest input) {
        return doctorService.issuePrescription(auth, input);
    }

    @GetMapping("/doctor/availability")
    public Map<String, Object> availability(Authentication auth) {
        return doctorService.availability(auth);
    }

    @PutMapping("/doctor/availability")
    public List<Map<String, Object>> saveAvailability(Authentication auth,
                                                      @RequestBody DoctorService.AvailabilityRequest input) {
        return doctorService.saveAvailability(auth, input);
    }

    @PostMapping("/doctor/availability/exceptions")
    public Map<String, Object> addException(Authentication auth,
                                            @RequestBody DoctorService.ExceptionRequest input) {
        return doctorService.addException(auth, input);
    }

    @DeleteMapping("/doctor/availability/exceptions/{id}")
    public void removeException(Authentication auth, @PathVariable String id) {
        doctorService.removeException(auth, id);
    }

    @GetMapping("/doctor/leave")
    public Map<String, Object> leave(Authentication auth) {
        return doctorService.leave(auth);
    }

    @PostMapping("/doctor/leave")
    public Map<String, Object> submitLeave(Authentication auth,
                                           @RequestBody DoctorService.LeaveRequest input) {
        return doctorService.submitLeave(auth, input);
    }

    @PostMapping("/doctor/leave/{id}/cancel")
    public Map<String, Object> cancelLeave(Authentication auth, @PathVariable String id) {
        return doctorService.cancelLeave(auth, id);
    }
}
