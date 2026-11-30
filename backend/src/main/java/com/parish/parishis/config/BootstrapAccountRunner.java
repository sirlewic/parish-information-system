package com.parish.parishis.config;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first account so there is someone who can sign in and create the others.
 * Runs only when the users table is empty AND PARISH_BOOTSTRAP_EMAIL / PARISH_BOOTSTRAP_PASSWORD are set.
 * After the first start, remove both variables.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class BootstrapAccountRunner implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    @Value("${parish.bootstrap.email:}") private String email;
    @Value("${parish.bootstrap.password:}") private String password;
    @Value("${parish.bootstrap.full-name:Parish Administrator}") private String fullName;
    @Value("${parish.bootstrap.role:SECRETARY}") private Role role;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank() || users.count() > 0) {
            return;
        }
        if (password.length() < 12) {
            throw new IllegalStateException("PARISH_BOOTSTRAP_PASSWORD must be at least 12 characters.");
        }
        User u = new User();
        u.setFullName(fullName);
        u.setEmail(email.trim().toLowerCase());
        u.setPasswordHash(encoder.encode(password));
        u.setRole(role);
        u.setVerified(true);
        u = users.save(u);
        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.CREATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .description("First account created at start-up (" + role + ")").build());
        log.info("Created first account {} with role {}", u.getEmail(), role);
    }
}
