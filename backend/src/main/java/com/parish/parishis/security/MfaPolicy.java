package com.parish.parishis.security;

import com.parish.parishis.domain.enums.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Which roles must use two-step verification (parish.mfa.required-roles), and the local-development switch. */
@Component
public class MfaPolicy {

    private final Set<Role> required;
    private final boolean enforce;

    public MfaPolicy(@Value("${parish.mfa.required-roles:VICAR,CURATE,SECRETARY,IT_ADMIN}") String roles,
                     @Value("${parish.mfa.enforce:true}") boolean enforce) {
        Set<Role> r = EnumSet.noneOf(Role.class);
        r.addAll(Arrays.stream(roles.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(Role::valueOf).collect(Collectors.toSet()));
        this.required = r;
        this.enforce = enforce;
    }

    /** True when this role may not use the system without it. Always false while enforcement is off (laptop only). */
    public boolean requiredFor(Role role) {
        return enforce && required.contains(role);
    }

    /** True when this role is in the required list, even if enforcement is off: used to stop them switching it off. */
    public boolean listedFor(Role role) {
        return required.contains(role);
    }
}
