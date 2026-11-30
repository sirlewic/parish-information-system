package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.PasswordResetToken;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.TokenPurpose;
import com.parish.parishis.domain.enums.UserStatus;
import com.parish.parishis.repository.PasswordResetTokenRepository;
import com.parish.parishis.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Emailed links for "forgot password" (30 minutes) and for first-time setup of accounts the Secretary
 * creates (48 hours). A link works once. Only the SHA-256 of the token is stored.
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final Duration RESET_LIFETIME = Duration.ofMinutes(30);
    private static final Duration INVITE_LIFETIME = Duration.ofHours(48);
    private static final int MAX_REQUESTS_PER_HOUR = 3;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final AuditService audit;

    @Value("${parish.public-base-url:http://localhost:8080}")
    private String baseUrl;

    /** Always behaves the same from the outside, so it cannot be used to find out who has an account. */
    @Transactional
    public void requestReset(String email) {
        if (email == null || email.isBlank()) {
            return;
        }
        users.findByEmailIgnoreCase(email.trim())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(u -> {
                    if (tokens.countByUserIdAndCreatedAtAfter(u.getId(), LocalDateTime.now().minusHours(1))
                            >= MAX_REQUESTS_PER_HOUR) {
                        return;
                    }
                    String link = issue(u, TokenPurpose.RESET, RESET_LIFETIME);
                    mail.send(u.getEmail(), "Reset your Parish IS password",
                            "Hello " + u.getFullName() + ",\n\n"
                            + "Use this link within 30 minutes to choose a new password:\n" + link + "\n\n"
                            + "If you did not ask for this, ignore this email; your password has not changed.\n");
                    audit.recordIndependent(AuditEntry.builder()
                            .module(AuditModule.SECURITY).action(AuditAction.UPDATE)
                            .tableName("users").recordId(u.getId()).actorUserId(u.getId()).affectedUserId(u.getId())
                            .description("Password reset link requested").build());
                });
    }

    /** First-time setup link for an account the Secretary created, or a re-sent one. @return true if emailed */
    @Transactional
    public boolean invite(User u) {
        String link = issue(u, TokenPurpose.INVITE, INVITE_LIFETIME);
        return mail.send(u.getEmail(), "Your Parish IS account",
                "Hello " + u.getFullName() + ",\n\n"
                + "An account has been created for you. Use this link within 48 hours to choose your password:\n"
                + link + "\n");
    }

    @Transactional(readOnly = true)
    public Optional<User> validate(String rawToken) {
        return find(rawToken).flatMap(t -> users.findById(t.getUserId()))
                .filter(u -> u.getStatus() == UserStatus.ACTIVE);
    }

    @Transactional
    public void complete(String rawToken, String newPassword) {
        PasswordPolicy.check(newPassword);
        PasswordResetToken t = find(rawToken).orElseThrow(
                () -> new AccountException("This link is invalid or has expired. Ask for a new one."));
        User u = users.findById(t.getUserId())
                .filter(x -> x.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new AccountException("This link is invalid or has expired. Ask for a new one."));

        u.setPasswordHash(encoder.encode(newPassword));
        users.save(u);
        tokens.invalidateAllFor(u.getId(), LocalDateTime.now());   // this link and any others

        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).actorUserId(u.getId()).affectedUserId(u.getId())
                .description(t.getPurpose() == TokenPurpose.INVITE ? "Password set from setup link"
                                                                   : "Password reset from emailed link")
                .build());
    }

    // ------------------------------------------------------------------

    private Optional<PasswordResetToken> find(String rawToken) {
        if (rawToken == null || rawToken.isBlank() || rawToken.length() > 100) {
            return Optional.empty();
        }
        return tokens.findByTokenHash(sha256(rawToken))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(LocalDateTime.now()));
    }

    private String issue(User u, TokenPurpose purpose, Duration lifetime) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PasswordResetToken t = new PasswordResetToken();
        t.setUserId(u.getId());
        t.setTokenHash(sha256(raw));
        t.setPurpose(purpose);
        t.setExpiresAt(LocalDateTime.now().plus(lifetime));
        tokens.save(t);
        return baseUrl.replaceAll("/+$", "") + "/reset-password?token=" + raw;
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
