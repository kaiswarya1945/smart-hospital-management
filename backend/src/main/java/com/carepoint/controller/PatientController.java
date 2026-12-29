package com.carepoint.backend.controller;

import com.carepoint.backend.service.PatientService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class PatientController {
    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping("/patients/me")
    public Map<String, Object> myProfile(Authentication authentication) {
        return patientService.myProfile(authentication);
    }

    @PatchMapping("/patients/me")
    public Map<String, Object> updateProfile(Authentication authentication,
                                             @RequestBody PatientService.ProfilePatch patch) {
        return patientService.updateProfile(authentication, patch);
    }

    @PostMapping("/appointments")
    public Map<String, Object> book(Authentication authentication,
                                    @RequestBody PatientService.BookRequest input) {
        return patientService.book(authentication, input);
    }

    @GetMapping("/appointments/me")
    public List<Map<String, Object>> myAppointments(Authentication authentication) {
        return patientService.myAppointments(authentication);
    }

    @PostMapping("/appointments/{id}/cancel")
    public Map<String, Object> cancel(Authentication authentication, @PathVariable String id) {
        return patientService.cancel(authentication, id);
    }

    @GetMapping("/prescriptions/me")
    public List<Map<String, Object>> prescriptions(Authentication authentication) {
        return patientService.prescriptions(authentication);
    }

    @GetMapping("/billing/me")
    public List<Map<String, Object>> invoices(Authentication authentication) {
        return patientService.invoices(authentication);
    }

    @GetMapping("/billing/me/payments")
    public List<Map<String, Object>> payments(Authentication authentication) {
        return patientService.payments(authentication);
    }

    @PostMapping("/billing/{invoiceId}/checkout")
    public Map<String, Object> checkout(Authentication authentication, @PathVariable String invoiceId,
                                        @RequestBody PatientService.CheckoutRequest input) {
        return patientService.checkout(authentication, invoiceId, input);
    }
}
