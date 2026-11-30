package com.parish.parishis.security;

import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.domain.enums.UserStatus;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Snapshot of the signed-in user, kept in the session. Carries no entity, so no lazy-loading surprises. */
@Getter
public class ParishUserDetails implements UserDetails {

    /** Granted to congregants whose Secretary verification is done (members-only notices, suggestions). */
    public static final String VERIFIED_MEMBER = "VERIFIED_MEMBER";

    private final Integer id;
    private final String fullName;
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final boolean verified;
    private final boolean away;
    private final boolean mfaEnabled;
    private final boolean enabled;
    private final boolean accountNonLocked;

    public ParishUserDetails(User u) {
        this(u, true);
    }

    public ParishUserDetails(User u, boolean accountNonLocked) {
        this.id = u.getId();
        this.fullName = u.getFullName();
        this.email = u.getEmail();
        this.passwordHash = u.getPasswordHash();
        this.role = u.getRole();
        this.verified = u.isVerified();
        this.away = u.isAway();
        this.mfaEnabled = u.isMfaEnabled();
        this.enabled = u.getStatus() == UserStatus.ACTIVE;
        this.accountNonLocked = accountNonLocked;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        List<GrantedAuthority> a = new ArrayList<>();
        a.add(new SimpleGrantedAuthority(role.authority()));
        if (verified) {
            a.add(new SimpleGrantedAuthority(VERIFIED_MEMBER));
        }
        return a;
    }

    /** True when nothing that decides what this user may do has changed. */
    boolean sameAccessAs(ParishUserDetails other) {
        return role == other.role && verified == other.verified && away == other.away
                && mfaEnabled == other.mfaEnabled
                && fullName.equals(other.fullName);
    }

    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return email; }
}
