package com.carepoint.backend.service;

import com.carepoint.backend.exception.ApiException;
import com.carepoint.backend.repository.DoctorRepository;
import com.carepoint.backend.repository.UserRepository;
import com.carepoint.backend.security.JwtService;
import com.carepoint.backend.util.DocumentMapper;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class AuthService {
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String devPassword;

    public AuthService(DoctorRepository doctorRepository, UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService,
                       @Value("${app.dev.seed-password:demo1234}") String devPassword) {
        this.doctorRepository = doctorRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.devPassword = devPassword;
    }

    public record RegisterRequest(@NotBlank @Size(min = 2) String fullName, @Email @NotBlank String email,
                                  @NotBlank @Size(min = 8) String password, String phone) {}
    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password, @NotBlank String expectedRole) {}

    public Map<String, Object> register(RegisterRequest input) {
        String email = input.email().trim().toLowerCase();
        if (userRepository.exists(Query.query(Criteria.where("email").is(email)))) {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_EXISTS", "An account with this email already exists");
        }
        Date now = new Date();
        org.bson.Document profile = new org.bson.Document("fullName", input.fullName().trim())
            .append("phone", input.phone())
            .append("dateOfBirth", null).append("gender", null).append("bloodGroup", null)
            .append("allergies", java.util.List.of()).append("emergencyContact", null).append("address", null);
        org.bson.Document user = new org.bson.Document("_id", "usr_" + java.util.UUID.randomUUID())
            .append("email", email).append("passwordHash", passwordEncoder.encode(input.password()))
            .append("role", "PATIENT").append("status", "ACTIVE").append("profile", profile)
            .append("mustChangePassword", false).append("createdAt", now).append("updatedAt", now).append("version", 1);
        userRepository.insert(user);
        return session(user);
    }

    public Map<String, Object> login(LoginRequest input) {
        org.bson.Document user = userRepository.findOne(Query.query(Criteria.where("email").is(input.email().trim().toLowerCase())), org.bson.Document.class);
        if (user == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        if (!passwordEncoder.matches(input.password(), user.getString("passwordHash"))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid email or password");
        }
        if (!"ACTIVE".equals(user.getString("status"))) throw new ApiException(HttpStatus.UNAUTHORIZED, "ACCOUNT_DISABLED", "This account is disabled");
        if (!input.expectedRole().equals(user.getString("role"))) throw new ApiException(HttpStatus.FORBIDDEN, "WRONG_PORTAL", "Please sign in using the correct portal");
        return session(user);
    }

    public Map<String, Object> logout(Authentication authentication) {
        return Map.of();
    }

    private Map<String, Object> session(org.bson.Document user) {
        String userId = user.getString("_id");
        String role = user.getString("role");
        String token = jwtService.createToken(userId, role);
        Map<String, Object> session = new LinkedHashMap<>();
        session.put("accessToken", token);
        session.put("expiresAt", jwtService.expiresAt(token).toString());
        session.put("user", DocumentMapper.publicUser(user));
        if ("DOCTOR".equals(role)) {
            org.bson.Document doctor = doctorRepository.findOne(Query.query(Criteria.where("userId").is(userId)), org.bson.Document.class);
            if (doctor != null) session.put("doctorId", doctor.getString("_id"));
        }
        return session;
    }
}
