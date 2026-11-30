package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.MfaRecoveryCode;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.repository.AuditLogRepository;
import com.parish.parishis.repository.MfaRecoveryCodeRepository;
import com.parish.parishis.repository.UserRepository;
import com.parish.parishis.security.MfaCrypto;
import com.parish.parishis.security.MfaPolicy;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.security.Totp;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/**
 * Two-step verification: authenticator-app codes (TOTP) with one-time recovery codes as the backup.
 *  - Required roles are listed in MfaPolicy; other roles may switch it on or off themselves.
 *  - 5 wrong codes in 15 minutes lock the second step for that account (counted from audit_log, like the password lock).
 *  - A code that was accepted once cannot be used again (mfa_last_step).
 *  - The Secretary can reset anyone's two-step except her own; her own last resort is the SQL in sql/006_mfa.sql.
 */
@Service
@RequiredArgsConstructor
public class MfaService {

    static final int MAX_FAILURES = 5;
    static final String FAILED_PREFIX = "Failed two-step code";
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";   // no I, O, 0, 1
    private static final int CODE_COUNT = 10;
    private static final int CODE_LENGTH = 10;

    private final UserRepository users;
    private final MfaRecoveryCodeRepository recovery;
    private final AuditLogRepository auditLogs;
    private final AuditService audit;
    private final MfaCrypto crypto;
    private final MfaPolicy policy;
    private final PasswordEncoder encoder;
    private final SecureRandom rng = new SecureRandom();

    @Value("${parish.name:Parish IS}")
    private String parishName;

    // ------------------------------------------------------------ set-up

    public String newSecret() {
        return Totp.newSecret();
    }

    /** What the authenticator app's QR code carries. */
    public String otpauthUri(String email, String secret) {
        String issuer = enc(parishName.isBlank() ? "Parish IS" : parishName);
        return "otpauth://totp/" + issuer + ":" + enc(email) + "?secret=" + secret
                + "&issuer=" + issuer + "&algorithm=SHA1&digits=6&period=30";
    }

    /** Confirms the first code from the app, switches two-step on and returns the recovery codes (shown once). */
    @Transactional
    public List<String> enrol(Integer userId, String secret, String code) {
        User u = load(userId);
        if (u.isMfaEnabled()) {
            throw new AccountException("Two-step verification is already on.");
        }
        failIfLocked(u);
        long step = Totp.verify(secret, clean(code), Instant.now().getEpochSecond());
        if (step < 0) {
            recordFailure(u);
            throw new AccountException("That code is not right. Check that your phone's clock is automatic and try the newest code.");
        }
        u.setMfaSecret(crypto.encrypt(secret));
        u.setMfaEnabled(true);
        u.setMfaLastStep(step);
        users.save(u);
        List<String> fresh = replaceRecoveryCodes(u.getId());
        audit.record(AuditEntry.builder()
                .module(AuditModule.SECURITY).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .description("Two-step verification turned on").build());
        return fresh;
    }

    // ------------------------------------------------------------ sign-in

    /** Accepts an authenticator code or an unused recovery code; throws AccountException otherwise. */
    @Transactional
    public void verifyLogin(Integer userId, String input) {
        User u = load(userId);
        if (!u.isMfaEnabled()) {
            return;
        }
        failIfLocked(u);
        String c = clean(input);
        boolean viaRecovery = false;
        boolean ok = false;
        if (c.matches("\\d{6}")) {
            long step = Totp.verify(crypto.decrypt(u.getMfaSecret()), c, Instant.now().getEpochSecond());
            if (step >= 0 && (u.getMfaLastStep() == null || step > u.getMfaLastStep())) {
                u.setMfaLastStep(step);
                users.save(u);
                ok = true;
            }
        } else if (c.length() == CODE_LENGTH) {
            var row = recovery.findByUserIdAndCodeHashAndUsedAtIsNull(userId, sha256(c));
            if (row.isPresent()) {
                row.get().setUsedAt(LocalDateTime.now());
                recovery.save(row.get());
                ok = true;
                viaRecovery = true;
            }
        }
        if (!ok) {
            recordFailure(u);
            throw new AccountException("That code is not right. Use the newest 6-digit code from your app, or a recovery code.");
        }
        audit.recordIndependent(AuditEntry.builder()
                .module(AuditModule.SECURITY).action(AuditAction.LOGIN)
                .tableName("users").recordId(u.getId()).actorUserId(u.getId()).affectedUserId(u.getId())
                .description(viaRecovery ? "Two-step passed with a recovery code" : "Two-step verification passed").build());
    }

    // ------------------------------------------------------------ own account

    @Transactional
    public void disable(ParishUserDetails me, String password, String code) {
        User u = load(me.getId());
        if (policy.listedFor(u.getRole())) {
            throw new AccountException("Your role must keep two-step verification on.");
        }
        if (password == null || !encoder.matches(password, u.getPasswordHash())) {
            throw new AccountException("Your password is not correct.");
        }
        verifyLogin(u.getId(), code);
        clear(u);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SECURITY).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .description("Two-step verification turned off").build());
    }

    /** New set of recovery codes (old ones stop working). Needs a current authenticator or recovery code. */
    @Transactional
    public List<String> regenerateRecoveryCodes(ParishUserDetails me, String code) {
        if (!load(me.getId()).isMfaEnabled()) {
            throw new AccountException("Turn on two-step verification first.");
        }
        verifyLogin(me.getId(), code);
        List<String> fresh = replaceRecoveryCodes(me.getId());
        audit.record(AuditEntry.builder()
                .module(AuditModule.SECURITY).action(AuditAction.UPDATE)
                .tableName("users").recordId(me.getId()).actorUserId(me.getId()).affectedUserId(me.getId())
                .description("Recovery codes regenerated").build());
        return fresh;
    }

    public long recoveryCodesLeft(Integer userId) {
        return recovery.countByUserIdAndUsedAtIsNull(userId);
    }

    // ------------------------------------------------------------ Secretary reset

    @PreAuthorize("hasRole('SECRETARY')")
    @Transactional
    public void resetFor(Integer targetId, ParishUserDetails by) {
        User u = load(targetId);
        if (u.getId().equals(by.getId())) {
            throw new AccountException("You cannot reset your own. Use a recovery code, or ask whoever administers the database.");
        }
        if (u.getRole() == Role.SECRETARY) {
            throw new AccountException("Another Secretary's two-step cannot be reset here. Ask whoever administers the database.");
        }
        if (!u.isMfaEnabled()) {
            return;
        }
        clear(u);
        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .description("Two-step verification reset by Secretary").build());
    }

    // ------------------------------------------------------------ helpers

    private void clear(User u) {
        u.setMfaEnabled(false);
        u.setMfaSecret(null);
        u.setMfaLastStep(null);
        users.save(u);
        recovery.deleteByUserId(u.getId());
    }

    private List<String> replaceRecoveryCodes(Integer userId) {
        recovery.deleteByUserId(userId);
        recovery.flush();
        List<String> plain = new ArrayList<>();
        for (int i = 0; i < CODE_COUNT; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < CODE_LENGTH; j++) {
                sb.append(CODE_ALPHABET.charAt(rng.nextInt(CODE_ALPHABET.length())));
            }
            String code = sb.toString();
            plain.add(code.substring(0, 5) + "-" + code.substring(5));
            recovery.save(new MfaRecoveryCode(userId, sha256(code)));
        }
        return plain;
    }

    private void failIfLocked(User u) {
        long failures = auditLogs.countByUserIdAndActionAndCreatedAtAfterAndDescriptionStartingWith(
                u.getId(), AuditAction.LOGIN_FAILED, LocalDateTime.now().minusMinutes(15), FAILED_PREFIX);
        if (failures >= MAX_FAILURES) {
            throw new AccountException("Too many wrong codes. Wait 15 minutes and try again.");
        }
    }

    private void recordFailure(User u) {
        audit.recordIndependent(AuditEntry.builder()
                .module(AuditModule.SECURITY).action(AuditAction.LOGIN_FAILED)
                .tableName("users").recordId(u.getId()).actorUserId(u.getId()).affectedUserId(u.getId())
                .newValue(Map.of("step", "two-step"))
                .description(FAILED_PREFIX + " for " + u.getEmail()).build());
    }

    private User load(Integer id) {
        return users.findById(id).orElseThrow(() -> new AccountException("That account no longer exists."));
    }

    /** Spaces and dashes are allowed when typing; recovery codes are case-insensitive. */
    private static String clean(String s) {
        return s == null ? "" : s.replaceAll("[\\s-]", "").toUpperCase();
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String enc(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
