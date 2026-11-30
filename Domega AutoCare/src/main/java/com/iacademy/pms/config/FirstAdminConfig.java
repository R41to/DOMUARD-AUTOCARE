package com.iacademy.pms.config;

import java.util.ArrayList;
import java.util.List;
import com.iacademy.pms.entity.Authority;
import com.iacademy.pms.entity.User;
import com.iacademy.pms.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Creates the first owner account on a fresh online install, where demo accounts are off.
 * Set ADMIN_EMAIL and ADMIN_PASSWORD (and optionally ADMIN_FIRST_NAME / ADMIN_LAST_NAME) for the first start.
 * Nothing happens once any admin exists, so the variables can stay set; change the password in the app afterwards.
 */
@Configuration
public class FirstAdminConfig {
    private static final Logger log = LoggerFactory.getLogger(FirstAdminConfig.class);

    @Bean
    CommandLineRunner firstAdmin(UserRepository users, PasswordEncoder passwords,
                                 @Value("${app.admin.email:}") String email,
                                 @Value("${app.admin.password:}") String password,
                                 @Value("${app.admin.first-name:Shop}") String firstName,
                                 @Value("${app.admin.last-name:Owner}") String lastName) {
        return args -> {
            if (email.isBlank() || password.isBlank()) return;
            boolean adminExists = users.findAll().stream()
                    .anyMatch(u -> u.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority())));
            if (adminExists) return;
            if (password.length() < 8 || password.length() > 30) {
                throw new IllegalStateException("ADMIN_PASSWORD must be 8 to 30 characters");
            }
            if (users.findByEmail(email.trim().toLowerCase()).isPresent() || users.findByEmail(email.trim()).isPresent()) {
                log.warn("ADMIN_EMAIL {} is already registered; no admin was created. Use another email.", email);
                return;
            }
            User admin = new User();
            admin.setFirstName(firstName);
            admin.setLastName(lastName);
            admin.setEmail(email.trim().toLowerCase());
            admin.setPassword(passwords.encode(password));
            admin.setAuthorities(new ArrayList<>(List.of(
                    new Authority("ROLE_USER"), new Authority("ROLE_STAFF"), new Authority("ROLE_ADMIN"))));
            users.save(admin);
            log.info("Created the first admin account: {}", admin.getEmail());
        };
    }
}
