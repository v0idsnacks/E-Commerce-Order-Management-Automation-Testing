package com.ecommerce.oms.config;

import com.ecommerce.oms.entity.Role;
import com.ecommerce.oms.entity.User;
import com.ecommerce.oms.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String customerEmail;
    private final String customerPassword;

    public DataSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.admin-email:admin@shop.local}") String adminEmail,
            @Value("${app.seed.admin-password:}") String adminPassword,
            @Value("${app.seed.customer-email:customer@shop.local}") String customerEmail,
            @Value("${app.seed.customer-password:}") String customerPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.customerEmail = customerEmail;
        this.customerPassword = customerPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedUserIfConfigured("Admin User", adminEmail, adminPassword, Role.ADMIN);
        seedUserIfConfigured("Demo Customer", customerEmail, customerPassword, Role.CUSTOMER);
    }

    private void seedUserIfConfigured(String name, String email, String rawPassword, Role role) {
        if (rawPassword == null || rawPassword.isBlank()) {
            log.info("Skipping seed user {} (set env password to enable)", email);
            return;
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        User user = new User();
        user.setFullName(name);
        user.setEmail(email.trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setEnabled(true);
        userRepository.save(user);
        log.info("Seeded {} account: {}", role, email);
    }
}
