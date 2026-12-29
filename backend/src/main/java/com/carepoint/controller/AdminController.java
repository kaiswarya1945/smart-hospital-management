package com.carepoint.backend.controller;

import com.carepoint.backend.service.AdminService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @PostMapping("/doctors")
    public Map<String, Object> createDoctor(@RequestBody AdminService.CreateDoctor input) {
        return adminService.createDoctor(input);
    }

    @PatchMapping("/doctors/{id}")
    public Map<String, Object> updateDoctor(@PathVariable String id,
                                            @RequestBody Map<String, Object> patch) {
        return adminService.updateDoctor(id, patch);
    }

    @PostMapping("/departments")
    public Map<String, Object> createDepartment(@RequestBody AdminService.DepartmentRequest input) {
        return adminService.createDepartment(input);
    }

    @PatchMapping("/departments/{id}")
    public Map<String, Object> updateDepartment(@PathVariable String id,
                                                @RequestBody Map<String, Object> patch) {
        return adminService.updateDepartment(id, patch);
    }

    @GetMapping("/appointments")
    public List<Map<String, Object>> appointments(@RequestParam(required = false) String status,
                                                   @RequestParam(required = false) String departmentId,
                                                   @RequestParam(required = false) String doctorId) {
        return adminService.appointments(status, departmentId, doctorId);
    }

    @PostMapping("/appointments/{appointmentId}/reschedule")
    public Map<String, Object> reschedule(Authentication auth, @PathVariable String appointmentId,
                                          @RequestBody AdminService.RescheduleRequest input) {
        return adminService.reschedule(auth, appointmentId, input);
    }

    @GetMapping("/leave")
    public List<Map<String, Object>> leave(@RequestParam(required = false) String status) {
        return adminService.leave(status);
    }

    @PostMapping("/leave/{leaveId}/decision")
    public Map<String, Object> decideLeave(Authentication auth, @PathVariable String leaveId,
                                           @RequestBody AdminService.DecisionRequest input) {
        return adminService.decideLeave(auth, leaveId, input);
    }

    @GetMapping("/analytics/visits")
    public Map<String, Object> analytics(@RequestParam(required = false) String fromDate,
                                         @RequestParam(required = false) String toDate,
                                         @RequestParam(required = false) String departmentId,
                                         @RequestParam(required = false) String doctorId) {
        return adminService.analytics(fromDate, toDate, departmentId, doctorId);
    }

    @GetMapping("/audit")
    public Map<String, Object> auditEvents(@RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return adminService.auditEvents(page, size);
    }

    @GetMapping("/settings/leave-policy")
    public Map<String, Object> leavePolicy() {
        return adminService.leavePolicy();
    }

    @PutMapping("/settings/leave-policy")
    public Map<String, Object> updatePolicy(Authentication auth,
                                            @RequestBody AdminService.PolicyRequest input) {
        return adminService.updatePolicy(auth, input);
    }
}
