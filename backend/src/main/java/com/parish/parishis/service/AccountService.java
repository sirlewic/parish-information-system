package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.domain.enums.UserStatus;
import com.parish.parishis.repository.UserRepository;
import com.parish.parishis.security.ParishUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Account rules in one place:
 *  - anyone can register, as an unverified CONGREGANT;
 *  - only the Secretary creates staff accounts, verifies congregants, and suspends or reactivates accounts;
 *  - "away" applies to the Vicar and the Curate: each sets their own, and the Secretary may set it for them.
 * The @PreAuthorize checks are a second lock behind the URL rules in SecurityConfig.
 */
@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final PasswordResetService resets;

    // ---------------------------------------------------------------- public sign-up

    @Transactional
    public User register(String fullName, String email, String phone, String password) {
        String mail = normalise(email);
        PasswordPolicy.check(password, fullName, mail);
        if (users.existsByEmailIgnoreCase(mail)) {
            throw new AccountException("An account with that email already exists. Try signing in instead.");
        }
        User u = new User();
        u.setFullName(fullName.trim());
        u.setEmail(mail);
        u.setPhone(blankToNull(phone));
        u.setPasswordHash(encoder.encode(password));
        u.setRole(Role.CONGREGANT);
        u.setVerified(false);
        u = users.save(u);

        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.CREATE)
                .tableName("users").recordId(u.getId()).actorUserId(u.getId()).affectedUserId(u.getId())
                .newValue(snapshot(u)).description("Congregant registered (awaiting verification)").build());
        return u;
    }

    // ---------------------------------------------------------------- Secretary actions

    public List<User> search(String q) {
        return q == null || q.isBlank()
                ? users.findAllByOrderByFullName()
                : users.findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrderByFullName(q.trim(), q.trim());
    }

    /** @return true if the setup link was emailed; false means the account exists but the email failed (use Resend). */
    @PreAuthorize("hasRole('SECRETARY')")
    @Transactional
    public boolean createStaff(String fullName, String email, String phone, Role role, ParishUserDetails by) {
        String mail = normalise(email);
        if (users.existsByEmailIgnoreCase(mail)) {
            throw new AccountException("An account with that email already exists.");
        }
        User u = new User();
        u.setFullName(fullName.trim());
        u.setEmail(mail);
        u.setPhone(blankToNull(phone));
        // Nobody knows this password: a random value that is never shown. The person sets their own via the emailed link.
        u.setPasswordHash(encoder.encode(UUID.randomUUID() + UUID.randomUUID().toString()));
        u.setRole(role);
        u.setVerified(true);
        u = users.save(u);

        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.CREATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .newValue(snapshot(u)).description("Account created for " + role.name()).build());
        return resets.invite(u);
    }

    @PreAuthorize("hasRole('SECRETARY')")
    @Transactional
    public boolean resendInvite(Integer userId) {
        User u = load(userId);
        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .description("Password setup link re-sent").build());
        return resets.invite(u);
    }

    @PreAuthorize("hasRole('SECRETARY')")
    @Transactional
    public void setVerified(Integer userId, boolean verified) {
        User u = load(userId);
        if (u.getRole() != Role.CONGREGANT) {
            throw new AccountException("Only congregant accounts need verification.");
        }
        if (u.isVerified() == verified) {
            return;
        }
        Map<String, Object> before = Map.of("is_verified", u.isVerified());
        u.setVerified(verified);
        users.save(u);
        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(verified ? AuditAction.APPROVE : AuditAction.REJECT)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .oldValue(before).newValue(Map.of("is_verified", verified))
                .description(verified ? "Member verified" : "Member verification removed").build());
    }

    @PreAuthorize("hasRole('SECRETARY')")
    @Transactional
    public void setStatus(Integer userId, UserStatus status, ParishUserDetails by) {
        User u = load(userId);
        if (u.getId().equals(by.getId())) {
            throw new AccountException("You cannot suspend your own account.");
        }
        if (u.getStatus() == status) {
            return;
        }
        if (status == UserStatus.SUSPENDED && u.getRole() == Role.SECRETARY
                && users.countByRoleAndStatus(Role.SECRETARY, UserStatus.ACTIVE) <= 1) {
            throw new AccountException("This is the only active Secretary account, so it cannot be suspended.");
        }
        Map<String, Object> before = Map.of("status", u.getStatus().name());
        u.setStatus(status);
        users.save(u);
        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .oldValue(before).newValue(Map.of("status", status.name()))
                .description(status == UserStatus.SUSPENDED ? "Account suspended" : "Account reactivated").build());
    }

    // ---------------------------------------------------------------- away status

    @PreAuthorize("isAuthenticated()")
    @Transactional
    public void setAway(Integer userId, boolean away, ParishUserDetails by) {
        User u = load(userId);
        if (u.getRole() != Role.VICAR && u.getRole() != Role.CURATE) {
            throw new AccountException("Away status applies to the Vicar and the Curate only.");
        }
        boolean self = u.getId().equals(by.getId());
        if (!self && by.getRole() != Role.SECRETARY) {
            throw new AccountException("You can only change your own away status.");
        }
        if (u.isAway() == away) {
            return;
        }
        u.setAway(away);
        users.save(u);
        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .oldValue(Map.of("is_away", !away)).newValue(Map.of("is_away", away))
                .description((away ? "Marked away" : "Marked back") + (self ? "" : " by Secretary")).build());
    }

    // ---------------------------------------------------------------- own password

    @PreAuthorize("isAuthenticated()")
    @Transactional
    public void changePassword(ParishUserDetails me, String current, String next) {
        User u = load(me.getId());
        if (current == null || !encoder.matches(current, u.getPasswordHash())) {
            throw new AccountException("Your current password is not correct.");
        }
        PasswordPolicy.check(next);
        if (encoder.matches(next, u.getPasswordHash())) {
            throw new AccountException("Choose a password you have not used on this account.");
        }
        u.setPasswordHash(encoder.encode(next));
        users.save(u);
        audit.record(AuditEntry.builder()
                .module(AuditModule.ACCOUNTS).action(AuditAction.UPDATE)
                .tableName("users").recordId(u.getId()).affectedUserId(u.getId())
                .description("Password changed").build());
    }

    // ---------------------------------------------------------------- helpers

    private User load(Integer id) {
        return users.findById(id).orElseThrow(() -> new AccountException("That account no longer exists."));
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    /** What goes into the audit log about an account. Never the password hash. */
    private static Map<String, Object> snapshot(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("full_name", u.getFullName());
        m.put("email", u.getEmail());
        m.put("role", u.getRole().name());
        m.put("is_verified", u.isVerified());
        m.put("status", u.getStatus().name());
        return m;
    }
}
