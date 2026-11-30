package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.CertificateTemplate;
import com.parish.parishis.domain.entity.IssuancePeriod;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.TemplateStatus;
import com.parish.parishis.repository.CertificateTemplateRepository;
import com.parish.parishis.repository.IssuancePeriodRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.web.form.PeriodForm;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * An issuance period is a window (usually 3 days to a week) during which one approved template is in use.
 * Certificates can only be created inside an open period of their type. Periods of one type cannot overlap.
 */
@Service
@RequiredArgsConstructor
public class IssuancePeriodService {

    /** A period may swap its template this many times. */
    public static final int MAX_TEMPLATE_CHANGES = 3;

    private final IssuancePeriodRepository periods;
    private final CertificateTemplateRepository templates;
    private final CertificatePermissions perms;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<IssuancePeriod> all(ParishUserDetails me) {
        if (!perms.canView(me)) throw new AccessDeniedException("Not allowed to view periods");
        return periods.findAllWithTemplate();
    }

    @Transactional
    public void open(PeriodForm f, ParishUserDetails me) {
        if (!perms.canRecord(me)) throw new AccessDeniedException("Not allowed to open periods");
        if (f.getEndDate().isBefore(f.getStartDate())) throw new ServiceException("The last day cannot be before the first day.");
        CertificateTemplate t = templates.findById(f.getTemplateId()).orElseThrow(() -> new ServiceException("Choose a template."));
        if (t.getStatus() != TemplateStatus.APPROVED) throw new ServiceException("Only an approved template can be used. Ask the Vicar to approve it.");
        if (t.getCertificateType() != f.getCertificateType()) throw new ServiceException("That template is for the other kind of certificate.");
        var clash = periods.findOverlapping(f.getCertificateType(), f.getStartDate(), f.getEndDate());
        if (!clash.isEmpty()) {
            throw new ServiceException("This overlaps the period \"" + clash.get(0).getPeriodName() + "\". Periods of one type cannot overlap.");
        }
        IssuancePeriod p = new IssuancePeriod();
        p.setPeriodName(f.getPeriodName().trim());
        p.setCertificateType(f.getCertificateType());
        p.setTemplate(t);
        p.setStartDate(f.getStartDate());
        p.setEndDate(f.getEndDate());
        p.setOpenedBy(me.getId());
        p = periods.save(p);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.CREATE)
                .tableName("issuance_periods").recordId(p.getId()).newValue(snapshot(p))
                .description("Issuance period opened: " + p.getPeriodName()).build());
    }

    /** Ends an open period today (the last day becomes today). */
    @Transactional
    public void closeToday(Integer id, ParishUserDetails me) {
        if (!perms.canRecord(me)) throw new AccessDeniedException("Not allowed to close periods");
        IssuancePeriod p = periods.findById(id).orElseThrow(() -> new NoSuchElementException("Period " + id + " not found"));
        LocalDate today = LocalDate.now();
        if (p.getEndDate().isBefore(today) || p.getStartDate().isAfter(today)) {
            throw new ServiceException("Only a period that is open today can be closed.");
        }
        Map<String, Object> before = snapshot(p);
        p.setEndDate(today);
        periods.save(p);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.UPDATE)
                .tableName("issuance_periods").recordId(id).oldValue(before).newValue(snapshot(p))
                .description("Issuance period closed early: " + p.getPeriodName()).build());
    }

    /**
     * Swaps the template of a period that has not ended. Certificates in the period print with the new template from now on
     * (the template is read when the PDF is made). Allowed MAX_TEMPLATE_CHANGES times per period.
     */
    @Transactional
    public void changeTemplate(Integer id, Integer templateId, ParishUserDetails me) {
        if (!perms.canRecord(me)) throw new AccessDeniedException("Not allowed to change a period's template");
        IssuancePeriod p = periods.findById(id).orElseThrow(() -> new NoSuchElementException("Period " + id + " not found"));
        if (p.getEndDate().isBefore(LocalDate.now())) throw new ServiceException("This period has ended. Its template can no longer be changed.");
        if (p.getTemplateChanges() >= MAX_TEMPLATE_CHANGES) {
            throw new ServiceException("This period has already had its template changed " + MAX_TEMPLATE_CHANGES + " times. Open a new period instead.");
        }
        CertificateTemplate t = templateId == null ? null : templates.findById(templateId).orElse(null);
        if (t == null) throw new ServiceException("Choose a template.");
        if (t.getStatus() != TemplateStatus.APPROVED) throw new ServiceException("Only an approved template can be used. Ask the Vicar to approve it.");
        if (t.getCertificateType() != p.getCertificateType()) throw new ServiceException("That template is for the other kind of certificate.");
        if (t.getId().equals(p.getTemplate().getId())) throw new ServiceException("That template is already in use for this period.");
        Map<String, Object> before = snapshot(p);
        p.setTemplate(t);
        p.setTemplateChanges(p.getTemplateChanges() + 1);
        periods.save(p);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.UPDATE)
                .tableName("issuance_periods").recordId(id).oldValue(before).newValue(snapshot(p))
                .description("Template changed for " + p.getPeriodName() + " (change " + p.getTemplateChanges() + " of " + MAX_TEMPLATE_CHANGES + ")").build());
    }

    private static Map<String, Object> snapshot(IssuancePeriod p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("period_name", p.getPeriodName());
        m.put("type", p.getCertificateType().name());
        m.put("template_id", p.getTemplate().getId());
        m.put("start_date", String.valueOf(p.getStartDate()));
        m.put("end_date", String.valueOf(p.getEndDate()));
        m.put("template_changes", p.getTemplateChanges());
        return m;
    }
}
