package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.BaptismRecord;
import com.parish.parishis.domain.entity.ConfirmationRecord;
import com.parish.parishis.domain.entity.SacramentSponsor;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.SponsorRole;
import com.parish.parishis.repository.BaptismRecordRepository;
import com.parish.parishis.repository.CertificateRepository;
import com.parish.parishis.repository.ConfirmationRecordRepository;
import com.parish.parishis.repository.SacramentSponsorRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.web.form.BaptismForm;
import com.parish.parishis.web.form.ConfirmationForm;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Baptism and confirmation registers. Viewing: Secretary, Vicar, Curate. Changing: Secretary.
 * Godparents are recorded on baptisms only. A record that already has a certificate cannot be deleted.
 */
@Service
@RequiredArgsConstructor
public class SacramentService {

    private final BaptismRecordRepository baptisms;
    private final ConfirmationRecordRepository confirmations;
    private final SacramentSponsorRepository sponsors;
    private final CertificateRepository certificates;
    private final CertificatePermissions perms;
    private final AuditService audit;

    // ------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public List<BaptismRecord> baptisms(String q, ParishUserDetails me) {
        requireView(me);
        return q == null || q.isBlank() ? baptisms.findTop100ByOrderByBaptismDateDesc()
                : baptisms.findByFullNameContainingIgnoreCaseOrderByBaptismDateDesc(q.trim());
    }

    @Transactional(readOnly = true)
    public List<ConfirmationRecord> confirmations(String q, ParishUserDetails me) {
        requireView(me);
        return q == null || q.isBlank() ? confirmations.findTop100ByOrderByConfirmationDateDesc()
                : confirmations.findByFullNameContainingIgnoreCaseOrderByConfirmationDateDesc(q.trim());
    }

    @Transactional(readOnly = true)
    public BaptismForm baptismForm(Integer id, ParishUserDetails me) {
        requireView(me);
        BaptismRecord b = baptism(id);
        BaptismForm f = new BaptismForm();
        f.setRegisterNo(b.getRegisterNo());
        f.setFullName(b.getFullName());
        f.setDateOfBirth(b.getDateOfBirth());
        f.setBaptismDate(b.getBaptismDate());
        f.setFatherName(b.getFatherName());
        f.setMotherName(b.getMotherName());
        f.setOfficiatingMinister(b.getOfficiatingMinister());
        List<BaptismForm.SponsorRow> rows = new ArrayList<>();
        for (SacramentSponsor s : sponsors.findByBaptismIdOrderBySequenceNo(id)) {
            BaptismForm.SponsorRow r = new BaptismForm.SponsorRow();
            r.setFullName(s.getFullName());
            r.setRole(s.getRole().name());
            r.setEligibilityConfirmed(s.isEligibilityConfirmed());
            rows.add(r);
        }
        while (rows.size() < 4) {
            rows.add(new BaptismForm.SponsorRow());
        }
        f.setSponsors(rows);
        return f;
    }

    @Transactional(readOnly = true)
    public ConfirmationForm confirmationForm(Integer id, ParishUserDetails me) {
        requireView(me);
        ConfirmationRecord c = confirmation(id);
        ConfirmationForm f = new ConfirmationForm();
        f.setRegisterNo(c.getRegisterNo());
        f.setFullName(c.getFullName());
        f.setDateOfBirth(c.getDateOfBirth());
        f.setConfirmationDate(c.getConfirmationDate());
        f.setOfficiatingBishop(c.getOfficiatingBishop());
        f.setBaptismId(c.getBaptism() == null ? null : c.getBaptism().getId());
        f.setBaptismDate(c.getBaptismDate());
        f.setBaptismParish(c.getBaptismParish());
        return f;
    }

    /** True if a certificate already exists for the record (shown on the record page). */
    @Transactional(readOnly = true)
    public boolean baptismHasCertificate(Integer id) { return certificates.existsByBaptismId(id); }

    @Transactional(readOnly = true)
    public boolean confirmationHasCertificate(Integer id) { return certificates.existsByConfirmationId(id); }

    // ------------------------------------------------------------ baptisms

    @Transactional
    public Integer saveBaptism(Integer id, BaptismForm f, ParishUserDetails me) {
        requireRecord(me);
        String reg = f.getRegisterNo().trim();
        baptisms.findByRegisterNo(reg).ifPresent(o -> {
            if (!o.getId().equals(id)) throw new ServiceException("That register number is already used by " + o.getFullName() + ".");
        });
        if (f.getBaptismDate().isBefore(f.getDateOfBirth())) {
            throw new ServiceException("The baptism date cannot be before the date of birth.");
        }
        BaptismRecord b = id == null ? new BaptismRecord() : baptism(id);
        Map<String, Object> before = id == null ? null : snapshot(b);
        b.setRegisterNo(reg);
        b.setFullName(f.getFullName().trim());
        b.setDateOfBirth(f.getDateOfBirth());
        b.setBaptismDate(f.getBaptismDate());
        b.setFatherName(blank(f.getFatherName()));
        b.setMotherName(blank(f.getMotherName()));
        b.setOfficiatingMinister(f.getOfficiatingMinister().trim());
        if (id == null) b.setRecordedBy(me.getId());
        b = baptisms.save(b);

        sponsors.deleteByBaptismId(b.getId());
        sponsors.flush();
        int seq = 1;
        List<String> names = new ArrayList<>();
        for (BaptismForm.SponsorRow r : f.getSponsors()) {
            if (r.getFullName() == null || r.getFullName().isBlank()) continue;
            SacramentSponsor s = new SacramentSponsor();
            s.setBaptism(b);
            s.setFullName(r.getFullName().trim());
            s.setRole("ADULT_SPONSOR".equals(r.getRole()) ? SponsorRole.ADULT_SPONSOR : SponsorRole.GODPARENT);
            s.setSequenceNo(seq++);
            s.setEligibilityConfirmed(r.isEligibilityConfirmed());
            sponsors.save(s);
            names.add(s.getFullName() + (s.isEligibilityConfirmed() ? " (eligible)" : ""));
        }
        Map<String, Object> after = snapshot(b);
        after.put("sponsors", names);
        audit.record(AuditEntry.builder().module(AuditModule.SACRAMENTS)
                .action(id == null ? AuditAction.CREATE : AuditAction.UPDATE)
                .tableName("baptism_records").recordId(b.getId()).oldValue(before).newValue(after)
                .description((id == null ? "Baptism recorded: " : "Baptism record corrected: ") + b.getFullName() + " (" + reg + ")").build());
        return b.getId();
    }

    @Transactional
    public void deleteBaptism(Integer id, ParishUserDetails me) {
        requireRecord(me);
        if (certificates.existsByBaptismId(id)) {
            throw new ServiceException("This baptism already has a certificate, so the record cannot be deleted.");
        }
        BaptismRecord b = baptism(id);
        Map<String, Object> before = snapshot(b);
        sponsors.deleteByBaptismId(id);
        baptisms.delete(b);
        audit.record(AuditEntry.builder().module(AuditModule.SACRAMENTS).action(AuditAction.DELETE)
                .tableName("baptism_records").recordId(id).oldValue(before)
                .description("Baptism record deleted: " + b.getFullName()).build());
    }

    // ------------------------------------------------------------ confirmations

    @Transactional
    public Integer saveConfirmation(Integer id, ConfirmationForm f, ParishUserDetails me) {
        requireRecord(me);
        String reg = f.getRegisterNo().trim();
        confirmations.findByRegisterNo(reg).ifPresent(o -> {
            if (!o.getId().equals(id)) throw new ServiceException("That register number is already used by " + o.getFullName() + ".");
        });
        ConfirmationRecord c = id == null ? new ConfirmationRecord() : confirmation(id);
        Map<String, Object> before = id == null ? null : snapshot(c);
        c.setRegisterNo(reg);
        c.setFullName(f.getFullName().trim());
        c.setDateOfBirth(f.getDateOfBirth());
        c.setConfirmationDate(f.getConfirmationDate());
        c.setOfficiatingBishop(f.getOfficiatingBishop().trim());
        if (f.getBaptismId() != null) {
            BaptismRecord b = baptism(f.getBaptismId());
            c.setBaptism(b);
            c.setBaptismDate(b.getBaptismDate());      // taken from our own register
            c.setBaptismParish(null);
        } else {
            c.setBaptism(null);
            c.setBaptismDate(f.getBaptismDate());
            c.setBaptismParish(blank(f.getBaptismParish()));
        }
        if (id == null) c.setRecordedBy(me.getId());
        c = confirmations.save(c);
        audit.record(AuditEntry.builder().module(AuditModule.SACRAMENTS)
                .action(id == null ? AuditAction.CREATE : AuditAction.UPDATE)
                .tableName("confirmation_records").recordId(c.getId()).oldValue(before).newValue(snapshot(c))
                .description((id == null ? "Confirmation recorded: " : "Confirmation record corrected: ") + c.getFullName() + " (" + reg + ")").build());
        return c.getId();
    }

    @Transactional
    public void deleteConfirmation(Integer id, ParishUserDetails me) {
        requireRecord(me);
        if (certificates.existsByConfirmationId(id)) {
            throw new ServiceException("This confirmation already has a certificate, so the record cannot be deleted.");
        }
        ConfirmationRecord c = confirmation(id);
        Map<String, Object> before = snapshot(c);
        confirmations.delete(c);
        audit.record(AuditEntry.builder().module(AuditModule.SACRAMENTS).action(AuditAction.DELETE)
                .tableName("confirmation_records").recordId(id).oldValue(before)
                .description("Confirmation record deleted: " + c.getFullName()).build());
    }

    // ------------------------------------------------------------------

    private BaptismRecord baptism(Integer id) {
        return baptisms.findById(id).orElseThrow(() -> new NoSuchElementException("Baptism record " + id + " not found"));
    }

    private ConfirmationRecord confirmation(Integer id) {
        return confirmations.findById(id).orElseThrow(() -> new NoSuchElementException("Confirmation record " + id + " not found"));
    }

    private void requireView(ParishUserDetails me) {
        if (!perms.canView(me)) throw new AccessDeniedException("Not allowed to view sacramental records");
    }

    private void requireRecord(ParishUserDetails me) {
        if (!perms.canRecord(me)) throw new AccessDeniedException("Not allowed to change sacramental records");
    }

    private static String blank(String v) { return v == null || v.isBlank() ? null : v.trim(); }

    private static Map<String, Object> snapshot(BaptismRecord b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("register_no", b.getRegisterNo());
        m.put("full_name", b.getFullName());
        m.put("date_of_birth", String.valueOf(b.getDateOfBirth()));
        m.put("baptism_date", String.valueOf(b.getBaptismDate()));
        m.put("father_name", b.getFatherName());
        m.put("mother_name", b.getMotherName());
        m.put("officiating_minister", b.getOfficiatingMinister());
        return m;
    }

    private static Map<String, Object> snapshot(ConfirmationRecord c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("register_no", c.getRegisterNo());
        m.put("full_name", c.getFullName());
        m.put("date_of_birth", String.valueOf(c.getDateOfBirth()));
        m.put("confirmation_date", String.valueOf(c.getConfirmationDate()));
        m.put("officiating_bishop", c.getOfficiatingBishop());
        m.put("baptism_id", c.getBaptism() == null ? null : c.getBaptism().getId());
        m.put("baptism_date", String.valueOf(c.getBaptismDate()));
        m.put("baptism_parish", c.getBaptismParish());
        return m;
    }
}
