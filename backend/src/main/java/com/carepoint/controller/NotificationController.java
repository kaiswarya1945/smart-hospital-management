package com.carepoint.backend.controller;

import com.carepoint.backend.service.NotificationService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<Map<String, Object>> list(Authentication authentication) {
        return notificationService.list(authentication);
    }

    @PostMapping("/{id}/read")
    public void read(Authentication authentication, @PathVariable String id) {
        notificationService.read(authentication, id);
    }

    @PostMapping("/read-all")
    public void readAll(Authentication authentication) {
        notificationService.readAll(authentication);
    }
}
