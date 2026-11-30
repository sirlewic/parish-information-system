package com.parish.parishis.security;

import com.parish.parishis.domain.enums.Role;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MfaPolicyTest {

    @Test
    void essentialRolesRequiredOthersOptional() {
        MfaPolicy p = new MfaPolicy("VICAR,CURATE,SECRETARY,IT_ADMIN", true);
        for (Role r : new Role[]{Role.VICAR, Role.CURATE, Role.SECRETARY, Role.IT_ADMIN}) {
            assertTrue(p.requiredFor(r), r.name());
        }
        for (Role r : new Role[]{Role.MEDIA_TEAM, Role.PRAISE_TEAM, Role.CONGREGANT}) {
            assertFalse(p.requiredFor(r), r.name());
            assertFalse(p.listedFor(r), r.name());
        }
    }

    @Test
    void laptopSwitchTurnsEnforcementOffButStillBlocksDisabling() {
        MfaPolicy p = new MfaPolicy("VICAR", false);
        assertFalse(p.requiredFor(Role.VICAR));
        assertTrue(p.listedFor(Role.VICAR));
    }
}
