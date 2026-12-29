package com.carepoint.backend.controller;

import com.carepoint.backend.service.DirectoryService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class DirectoryController {
    private final DirectoryService directoryService;

    public DirectoryController(DirectoryService directoryService) {
        this.directoryService = directoryService;
    }

    @GetMapping("/departments")
    public List<Map<String, Object>> departments(
        @RequestParam(defaultValue = "false") boolean includeInactive) {
        return directoryService.departments(includeInactive);
    }

    @GetMapping("/treatments")
    public List<Map<String, Object>> treatments(@RequestParam(required = false) String departmentId) {
        return directoryService.treatments(departmentId);
    }

    @GetMapping("/doctors")
    public List<Map<String, Object>> doctors(@RequestParam(required = false) String search,
                                             @RequestParam(required = false) String departmentId,
                                             @RequestParam(defaultValue = "false") boolean includeInactive) {
        return directoryService.doctors(search, departmentId, includeInactive);
    }

    @GetMapping("/doctors/{doctorId}")
    public Map<String, Object> doctor(@PathVariable String doctorId) {
        return directoryService.doctor(doctorId);
    }

    @GetMapping("/doctors/{doctorId}/slots")
    public List<Map<String, Object>> slots(@PathVariable String doctorId,
                                           @RequestParam(required = false) String date) {
        return directoryService.slots(doctorId, date);
    }
}
