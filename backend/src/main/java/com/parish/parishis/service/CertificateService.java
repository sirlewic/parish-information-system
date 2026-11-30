package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.*;
import com.parish.parishis.domain.enums.*;
import com.parish.parishis.repository.*;
import com.parish.parishis.security.ParishUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The life of one certificate:
 *   PENDING     Secretary created it inside an open issuance period
 *   AUTHORISED  the Vicar authorised it
 *   PRINTED     the PDF was printed (can be reprinted until issued); signing and sealing happen on paper
 *   ISSUED      the signed copy was uploaded
 * Each step is audited. Creating needs an open period of that type; one certificate per record.
 */
@Service
@RequiredArgsConstructor
public class CertificateService {

    public record Row(Integer id, String number, CertificateType type, String name, String registerNo,
                      CertificateStatus status, String period, int printCount) {}

    public record Detail(Certificate c, String name, String registerNo, String periodName, String templateName,
                         Map<String, String> facts, List<CertificateDocument> documents) {}

    private static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private final CertificateRepository certificates;
    private final CertificateDocumentRepository documents;
    private final IssuancePeriodRepository periods;
    private final BaptismRecordRepository baptisms;
    private final ConfirmationRecordRepository confirmations;
    private final SacramentSponsorRepository sponsors;
    private final CertificateDocumentService documentService;
    private final CertificatePdfService pdf;
    private final CertificateTemplateService templates;
    private final CertificatePermissions perms;
    private final AuditService audit;

    @Value("${parish.name:St. Parish}")
    private String parishName;

    // ------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public List<Row> list(CertificateStatus status, ParishUserDetails me) {
        requireView(me);
        List<Certificate> found = status == null ? certificates.findAllForList() : certificates.findByStatusForList(status);
        return found.stream().map(this::row).toList();
    }

    /** How many certificates are at a stage. Used by the dashboard cards. */
    @Transactional(readOnly = true)
    public long count(CertificateStatus status, ParishUserDetails me) {
        requireView(me);
        return certificates.countByStatus(status);
    }

    @Transactional(readOnly = true)
    public Detail detail(Integer id, ParishUserDetails me) {
        requireView(me);
        Certificate c = find(id);
        return new Detail(c, nameOf(c), registerOf(c), c.getPeriod().getPeriodName(),
                c.getPeriod().getTemplate().getTemplateName() + " v" + c.getPeriod().getTemplate().getVersion(),
                facts(c), documents.findByCertificateIdOrderByDocTypeAscVersionNoDesc(id));
    }

    @Transactional(readOnly = true)
    public CertificateDocument document(Integer docId, ParishUserDetails me) {
        requireView(me);
        return documents.findById(docId).orElseThrow(() -> new NoSuchElementException("Document " + docId + " not found"));
    }

    // ------------------------------------------------------------ steps

    @Transactional
    public Integer create(CertificateType type, Integer recordId, ParishUserDetails me) {
        if (!perms.canRecord(me)) throw new AccessDeniedException("Not allowed to create certificates");
        LocalDate today = LocalDate.now();
        IssuancePeriod period = periods.findOpen(type, today).orElseThrow(() -> new ServiceException(
                "No issuance period is open for " + type.name().toLowerCase() + " certificates today. Open one first under Periods."));

        Certificate c = new Certificate();
        c.setCertificateType(type);
        c.setPeriod(period);
        if (type == CertificateType.BAPTISM) {
            if (certificates.existsByBaptismId(recordId)) throw new ServiceException("This baptism already has a certificate.");
            c.setBaptism(baptisms.findById(recordId).orElseThrow(() -> new NoSuchElementException("Baptism record not found")));
        } else {
            if (certificates.existsByConfirmationId(recordId)) throw new ServiceException("This confirmation already has a certificate.");
            c.setConfirmation(confirmations.findById(recordId).orElseThrow(() -> new NoSuchElementException("Confirmation record not found")));
        }
        c.setCertificateNo(nextNumber(type));
        c.setStatus(CertificateStatus.PENDING);
        c.setPrintCount(0);
        c = certificates.save(c);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.CREATE)
                .tableName("certificates").recordId(c.getId())
                .newValue(Map.of("certificate_no", c.getCertificateNo(), "type", type.name(), "period", period.getPeriodName(), "for", nameOf(c)))
                .description("Certificate " + c.getCertificateNo() + " created for " + nameOf(c)).build());
        return c.getId();
    }

    @Transactional
    public void authorise(Integer id, ParishUserDetails me) {
        if (!perms.canAuthorise(me)) throw new AccessDeniedException("Only the Vicar authorises certificates");
        Certificate c = find(id);
        if (c.getStatus() != CertificateStatus.PENDING) throw new ServiceException("Only a pending certificate can be authorised.");
        c.setStatus(CertificateStatus.AUTHORISED);
        c.setAuthorisedBy(me.getId());
        c.setAuthorisedAt(LocalDateTime.now());
        certificates.save(c);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.APPROVE)
                .tableName("certificates").recordId(id)
                .oldValue(Map.of("status", "PENDING")).newValue(Map.of("status", "AUTHORISED"))
                .description("Certificate " + c.getCertificateNo() + " authorised").build());
    }

    /** Counts a print and moves AUTHORISED to PRINTED. May be repeated until the certificate is issued. The PDF itself comes from pdf(). */
    @Transactional
    public void markPrinted(Integer id, ParishUserDetails me) {
        if (!perms.canHandle(me)) throw new AccessDeniedException("Not allowed to print certificates");
        Certificate c = find(id);
        if (c.getStatus() != CertificateStatus.AUTHORISED && c.getStatus() != CertificateStatus.PRINTED) {
            throw new ServiceException("A certificate can be printed once the Vicar has authorised it, and not after it is issued.");
        }
        String old = c.getStatus().name();
        c.setStatus(CertificateStatus.PRINTED);
        c.setPrintedBy(me.getId());
        c.setPrintedAt(LocalDateTime.now());
        c.setPrintCount(c.getPrintCount() + 1);
        certificates.save(c);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.PRINT)
                .tableName("certificates").recordId(id)
                .oldValue(Map.of("status", old)).newValue(Map.of("status", "PRINTED", "print_count", c.getPrintCount()))
                .description("Certificate " + c.getCertificateNo() + " printed (print " + c.getPrintCount() + ")").build());
    }

    /**
     * Makes the PDF without changing anything. withTemplate = true draws the period's approved template behind the text;
     * false prints the text only, for pre-printed stationery.
     */
    @Transactional(readOnly = true)
    public byte[] pdf(Integer id, boolean withTemplate, ParishUserDetails me) {
        if (!perms.canHandle(me)) throw new AccessDeniedException("Not allowed to print certificates");
        Certificate c = find(id);
        if (c.getStatus() != CertificateStatus.PRINTED) {
            throw new ServiceException("Print the certificate first.");
        }
        byte[] tpl = null;
        boolean isPdf = false;
        if (withTemplate) {
            CertificateTemplate t = c.getPeriod().getTemplate();
            try (java.io.InputStream in = templates.file(t).getInputStream()) {
                tpl = in.readAllBytes();
                isPdf = t.getFileType() == FileType.PDF;
            } catch (java.io.IOException | RuntimeException e) {
                throw new ServiceException("The template file could not be read. Print the text only, or upload the template again.");
            }
        }
        return pdf.render(c.getCertificateType(), printValues(c), tpl, isPdf);
    }

    /** Uploads the signed and sealed copy and marks the certificate ISSUED. */
    @Transactional
    public void issue(Integer id, MultipartFile signedCopy, ParishUserDetails me) {
        if (!perms.canHandle(me)) throw new AccessDeniedException("Not allowed to issue certificates");
        Certificate c = find(id);
        if (c.getStatus() != CertificateStatus.PRINTED) {
            throw new ServiceException("Print the certificate first. The signed copy is uploaded after it has been signed and sealed.");
        }
        documentService.upload(id, DocType.FINAL_COPY, "Signed and sealed copy", signedCopy, me);
        c.setStatus(CertificateStatus.ISSUED);
        c.setIssuedAt(LocalDateTime.now());
        certificates.save(c);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.UPDATE)
                .tableName("certificates").recordId(id)
                .oldValue(Map.of("status", "PRINTED")).newValue(Map.of("status", "ISSUED"))
                .description("Certificate " + c.getCertificateNo() + " issued").build());
    }

    /** A supporting document (application form, ID copy, ...). Allowed at any stage. */
    @Transactional
    public void addSupporting(Integer id, String description, MultipartFile file, ParishUserDetails me) {
        if (!perms.canHandle(me)) throw new AccessDeniedException("Not allowed to upload documents");
        find(id);
        documentService.upload(id, DocType.SUPPORTING, description, file, me);
    }

    // ------------------------------------------------------------------

    private Certificate find(Integer id) {
        return certificates.findById(id).orElseThrow(() -> new NoSuchElementException("Certificate " + id + " not found"));
    }

    private void requireView(ParishUserDetails me) {
        if (!perms.canView(me)) throw new AccessDeniedException("Not allowed to view certificates");
    }

    private Row row(Certificate c) {
        return new Row(c.getId(), c.getCertificateNo(), c.getCertificateType(), nameOf(c), registerOf(c),
                c.getStatus(), c.getPeriod().getPeriodName(), c.getPrintCount());
    }

    private static String nameOf(Certificate c) {
        return c.getBaptism() != null ? c.getBaptism().getFullName() : c.getConfirmation().getFullName();
    }

    private static String registerOf(Certificate c) {
        return c.getBaptism() != null ? c.getBaptism().getRegisterNo() : c.getConfirmation().getRegisterNo();
    }

    /** BAP-2026-0001 / CON-2026-0001. Counts existing certificates of the type; skips forward if a number is taken. */
    private String nextNumber(CertificateType type) {
        String prefix = (type == CertificateType.BAPTISM ? "BAP-" : "CON-") + LocalDate.now().getYear() + "-";
        long n = certificates.countByCertificateType(type) + 1;
        String no;
        do {
            no = prefix + String.format("%04d", n++);
        } while (certificates.findByCertificateNo(no).isPresent());
        return no;
    }

    private Map<String, String> facts(Certificate c) {
        Map<String, String> m = new LinkedHashMap<>();
        if (c.getBaptism() != null) {
            BaptismRecord b = c.getBaptism();
            m.put("Date of birth", fmt(b.getDateOfBirth()));
            m.put("Baptism date", fmt(b.getBaptismDate()));
            m.put("Parents", parents(b));
            m.put("Godparents", godparents(b.getId()));
            m.put("Officiating minister", b.getOfficiatingMinister());
        } else {
            ConfirmationRecord k = c.getConfirmation();
            m.put("Date of birth", fmt(k.getDateOfBirth()));
            m.put("Baptism", baptismText(k));
            m.put("Confirmation date", fmt(k.getConfirmationDate()));
            m.put("Officiating bishop", k.getOfficiatingBishop());
        }
        m.values().removeIf(v -> v == null || v.isBlank());
        return m;
    }

    private Map<String, String> printValues(Certificate c) {
        Map<String, String> v = new HashMap<>();
        v.put("certificateNo", c.getCertificateNo());
        v.put("parish", parishName);
        v.put("fullName", nameOf(c));
        v.put("registerNo", "Register no. " + registerOf(c));
        v.put("issueDate", fmt(LocalDate.now()));
        if (c.getBaptism() != null) {
            BaptismRecord b = c.getBaptism();
            v.put("dateOfBirth", "Born " + fmt(b.getDateOfBirth()));
            v.put("baptismDate", "Baptised on " + fmt(b.getBaptismDate()));
            String p = parents(b);
            if (!p.isBlank()) v.put("parents", "Child of " + p);
            String g = godparents(b.getId());
            if (!g.isBlank()) v.put("godparents", "Godparents: " + g);
            v.put("minister", "By " + b.getOfficiatingMinister());
        } else {
            ConfirmationRecord k = c.getConfirmation();
            if (k.getDateOfBirth() != null) v.put("dateOfBirth", "Born " + fmt(k.getDateOfBirth()));
            String bt = baptismText(k);
            if (!bt.isBlank()) v.put("baptismDetails", "Baptised " + bt);
            v.put("confirmationDate", "Confirmed on " + fmt(k.getConfirmationDate()));
            v.put("bishop", "By " + k.getOfficiatingBishop());
        }
        return v;
    }

    private String godparents(Integer baptismId) {
        return sponsors.findByBaptismIdOrderBySequenceNo(baptismId).stream()
                .filter(SacramentSponsor::isEligibilityConfirmed)
                .map(SacramentSponsor::getFullName).collect(Collectors.joining(", "));
    }

    private static String parents(BaptismRecord b) {
        return Stream.of(b.getFatherName(), b.getMotherName())
                .filter(s -> s != null && !s.isBlank()).collect(Collectors.joining(" and "));
    }

    private static String baptismText(ConfirmationRecord k) {
        String date = k.getBaptismDate() == null ? "" : fmt(k.getBaptismDate());
        String where = k.getBaptism() != null ? "in this parish" : (k.getBaptismParish() == null ? "" : "at " + k.getBaptismParish());
        return (date + " " + where).trim();
    }

    private static String fmt(LocalDate d) {
        return d == null ? "" : d.format(LONG);
    }
}
