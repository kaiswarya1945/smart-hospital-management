package com.carepoint.backend.config;

import com.carepoint.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class SeedAccountConfig implements CommandLineRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String password;

    public SeedAccountConfig(UserRepository userRepository, PasswordEncoder passwordEncoder,
                             @Value("${app.dev.seed-password:demo1234}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.password = password;
    }

    @Override
    public void run(String... args) {
        String hash = passwordEncoder.encode(password);
        userRepository.findAll(org.bson.Document.class).forEach(user -> {
            String value = user.getString("passwordHash");
            if (value == null || value.startsWith("$2b$12$SYNTHETIC") || !value.startsWith("$2")) {
                userRepository.updateFirst(
                    Query.query(Criteria.where("_id").is(user.getString("_id"))),
                    new Update().set("passwordHash", hash).set("updatedAt", new java.util.Date()));
            }
        });
    }
}
