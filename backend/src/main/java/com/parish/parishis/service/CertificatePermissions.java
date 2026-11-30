package com.parish.parishis.service;

import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.security.ParishUserDetails;
import org.springframework.stereotype.Component;

/**
 * Who may do what with records and certificates. This is the one place to change those rules.
 *
 *  - view:      Secretary, Vicar, Curate
 *  - record:    Secretary (records, templates, periods, creating and printing certificates, uploading documents)
 *  - authorise: Vicar only (authorising a certificate, approving or retiring a template). The Curate does not
 *               stand in; certificates wait for the Vicar's return.
 *  - handle:    Secretary or Vicar (print, upload the signed copy)
 */
@Component
public class CertificatePermissions {

    public boolean canView(ParishUserDetails me) {
        return me != null && (me.getRole() == Role.SECRETARY || me.getRole() == Role.VICAR || me.getRole() == Role.CURATE);
    }

    public boolean canRecord(ParishUserDetails me) {
        return me != null && me.getRole() == Role.SECRETARY;
    }

    public boolean canAuthorise(ParishUserDetails me) {
        return me != null && me.getRole() == Role.VICAR;
    }

    public boolean canHandle(ParishUserDetails me) {
        return me != null && (me.getRole() == Role.SECRETARY || me.getRole() == Role.VICAR);
    }
}
