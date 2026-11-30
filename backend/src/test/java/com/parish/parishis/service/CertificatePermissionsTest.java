package com.parish.parishis.service;

import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.security.ParishUserDetails;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The rules for who may do what with certificates. If these change on purpose, change the tests with them. */
class CertificatePermissionsTest {

    private final CertificatePermissions perms = new CertificatePermissions();

    private static ParishUserDetails as(Role role) {
        User u = new User();
        u.setId(1);
        u.setFullName("Test User");
        u.setEmail("test@test.parish");
        u.setPasswordHash("not-a-real-hash");
        u.setRole(role);
        return new ParishUserDetails(u);
    }

    @Test
    void secretaryVicarAndCurateMayView() {
        assertTrue(perms.canView(as(Role.SECRETARY)));
        assertTrue(perms.canView(as(Role.VICAR)));
        assertTrue(perms.canView(as(Role.CURATE)));
        for (Role r : new Role[]{Role.IT_ADMIN, Role.MEDIA_TEAM, Role.PRAISE_TEAM, Role.CONGREGANT}) {
            assertFalse(perms.canView(as(r)), r.name());
        }
    }

    @Test
    void onlyTheSecretaryRecords() {
        assertTrue(perms.canRecord(as(Role.SECRETARY)));
        for (Role r : new Role[]{Role.VICAR, Role.CURATE, Role.IT_ADMIN, Role.CONGREGANT}) {
            assertFalse(perms.canRecord(as(r)), r.name());
        }
    }

    @Test
    void onlyTheVicarAuthorises_theCurateDoesNotStandIn() {
        assertTrue(perms.canAuthorise(as(Role.VICAR)));
        assertFalse(perms.canAuthorise(as(Role.CURATE)));
        assertFalse(perms.canAuthorise(as(Role.SECRETARY)));
    }

    @Test
    void secretaryAndVicarHandlePrintingAndIssuing() {
        assertTrue(perms.canHandle(as(Role.SECRETARY)));
        assertTrue(perms.canHandle(as(Role.VICAR)));
        assertFalse(perms.canHandle(as(Role.CURATE)));
    }

    @Test
    void nobodyIsNotAllowedToDoAnything() {
        assertFalse(perms.canView(null));
        assertFalse(perms.canRecord(null));
        assertFalse(perms.canAuthorise(null));
        assertFalse(perms.canHandle(null));
    }
}
