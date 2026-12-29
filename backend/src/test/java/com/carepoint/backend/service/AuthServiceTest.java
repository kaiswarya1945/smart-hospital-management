package com.carepoint.backend.service;

import com.carepoint.backend.exception.ApiException;
import com.carepoint.backend.repository.DoctorRepository;
import com.carepoint.backend.repository.UserRepository;
import com.carepoint.backend.security.JwtService;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private UserRepository users;
    private DoctorRepository doctors;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        doctors = mock(DoctorRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtService = mock(JwtService.class);
        service = new AuthService(doctors, users, passwordEncoder, jwtService, "demo1234");
    }

    @Test
    void loginRejectsUnknownAccount() {
        when(users.findOne(any(Query.class), eq(Document.class))).thenReturn(null);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.login(new AuthService.LoginRequest("missing@example.com", "bad-password", "PATIENT")));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
        assertEquals("INVALID_CREDENTIALS", exception.getCode());
    }

    @Test
    void loginRejectsWrongPortalRole() {
        Document user = new Document("_id", "usr_patient")
            .append("email", "patient@example.com")
            .append("passwordHash", "encoded")
            .append("role", "PATIENT")
            .append("status", "ACTIVE")
            .append("profile", new Document("fullName", "Test Patient"));
        when(users.findOne(any(Query.class), eq(Document.class))).thenReturn(user);
        when(passwordEncoder.matches("demo1234", "encoded")).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.login(new AuthService.LoginRequest("patient@example.com", "demo1234", "DOCTOR")));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
        assertEquals("WRONG_PORTAL", exception.getCode());
    }

    @Test
    void registrationRejectsExistingEmail() {
        when(users.exists(any(Query.class))).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.register(new AuthService.RegisterRequest(
                "Test Patient", "patient@example.com", "demo1234", null)));

        assertEquals(HttpStatus.CONFLICT, exception.getStatus());
        assertEquals("EMAIL_EXISTS", exception.getCode());
    }
}
