package com.easy.order.config;

import com.easy.order.entity.Role;
import com.easy.order.entity.User;
import com.easy.order.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds a single admin account on startup when none exists for {@link AdminProperties#getEmail()}.
 * Public registration always creates CUSTOMER accounts — admins are not self-service.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AdminProperties adminProperties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminBootstrap(
            AdminProperties adminProperties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.adminProperties = adminProperties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!adminProperties.isBootstrapEnabled()) {
            return;
        }

        String email = adminProperties.getEmail();
        if (email == null || email.isBlank()) {
            log.warn("Admin bootstrap enabled but app.admin.email is blank; skipping");
            return;
        }

        if (userRepository.existsByEmail(email)) {
            log.debug("Bootstrap admin already exists: {}", email);
            return;
        }

        User admin = new User();
        admin.setName(adminProperties.getName());
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(adminProperties.getPassword()));
        admin.setRole(Role.ADMIN);
        userRepository.save(admin);

        log.info("Bootstrap admin created: {}", email);
    }
}
