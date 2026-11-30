package com.parish.parishis.security;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationFailureLockedEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

/** Turns Spring Security's sign-in events into audit_log rows (module SECURITY). */
@Component
@RequiredArgsConstructor
class AuthAuditListener {

    private final AuditService audit;
    private final UserRepository users;

    @EventListener
    void onSuccess(AuthenticationSuccessEvent e) {
        if (e.getAuthentication().getPrincipal() instanceof ParishUserDetails p) {
            audit.recordIndependent(AuditEntry.builder()
                    .module(AuditModule.SECURITY).action(AuditAction.LOGIN)
                    .tableName("users").recordId(p.getId()).actorUserId(p.getId())
                    .description("Signed in").build());
        }
    }

    @EventListener
    void onFailure(AbstractAuthenticationFailureEvent e) {
        String attempted = String.valueOf(e.getAuthentication().getName());
        Integer userId = users.findByEmailIgnoreCase(attempted.trim()).map(u -> u.getId()).orElse(null);
        // Attempts made while locked are logged but do not count, so the lock ends 15 minutes after the 5th real failure.
        String text = e instanceof AuthenticationFailureLockedEvent
                ? "Sign-in blocked (too many attempts) for " + attempted
                : LoginThrottle.FAILED_PREFIX + " for " + attempted;
        audit.recordIndependent(AuditEntry.builder()
                .module(AuditModule.SECURITY).action(AuditAction.LOGIN_FAILED)
                .tableName("users").recordId(userId).actorUserId(userId)
                .description(text).build());
    }
}
