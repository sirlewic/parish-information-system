package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.CertificateTemplate;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.CertificateType;
import com.parish.parishis.domain.enums.TemplateStatus;
import com.parish.parishis.repository.CertificateTemplateRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.storage.FileStorageService;
import com.parish.parishis.storage.StorageCategory;
import com.parish.parishis.storage.StoredFile;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/** The Secretary uploads a template (PENDING); the Vicar approves it (APPROVED) or retires it (RETIRED). */
@Service
@RequiredArgsConstructor
public class CertificateTemplateService {

    private final CertificateTemplateRepository templates;
    private final FileStorageService storage;
    private final CertificatePermissions perms;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public List<CertificateTemplate> all(ParishUserDetails me) {
        requireView(me);
        return templates.findAllByOrderByUploadedAtDesc();
    }

    @Transactional(readOnly = true)
    public List<CertificateTemplate> approved(CertificateType type, ParishUserDetails me) {
        requireView(me);
        return templates.findByCertificateTypeAndStatusOrderByUploadedAtDesc(type, TemplateStatus.APPROVED);
    }

    @Transactional(readOnly = true)
    public CertificateTemplate get(Integer id, ParishUserDetails me) {
        requireView(me);
        return templates.findById(id).orElseThrow(() -> new NoSuchElementException("Template " + id + " not found"));
    }

    public Resource file(CertificateTemplate t) {
        return storage.load(t.getFilePath());
    }

    @Transactional
    public void upload(String name, CertificateType type, String version, MultipartFile file, ParishUserDetails me) {
        if (!perms.canRecord(me)) throw new AccessDeniedException("Not allowed to upload templates");
        if (templates.existsByCertificateTypeAndTemplateNameIgnoreCaseAndVersion(type, name.trim(), version.trim())) {
            throw new ServiceException("A " + type.name().toLowerCase() + " template named \"" + name.trim()
                    + "\" version " + version.trim() + " already exists. Change the name or the version number.");
        }
        StoredFile sf = storage.store(file, StorageCategory.CERTIFICATE_TEMPLATES);
        CertificateTemplate t = new CertificateTemplate();
        t.setTemplateName(name.trim());
        t.setCertificateType(type);
        t.setVersion(version.trim());
        t.setStatus(TemplateStatus.PENDING);
        t.setFilePath(sf.relativePath());
        t.setOriginalName(sf.originalName());
        t.setFileType(sf.fileType());
        t.setFileSize(sf.sizeBytes());
        t.setSha256(sf.sha256());
        t.setUploadedBy(me.getId());
        t = templates.save(t);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.UPLOAD)
                .tableName("certificate_templates").recordId(t.getId())
                .newValue(Map.of("name", t.getTemplateName(), "type", type.name(), "version", t.getVersion(), "sha256", sf.sha256()))
                .description("Certificate template uploaded: " + t.getTemplateName() + " v" + t.getVersion()).build());
    }

    @Transactional
    public void approve(Integer id, ParishUserDetails me) {
        if (!perms.canAuthorise(me)) throw new AccessDeniedException("Only the Vicar approves templates");
        CertificateTemplate t = templates.findById(id).orElseThrow(() -> new NoSuchElementException("Template " + id + " not found"));
        if (t.getStatus() != TemplateStatus.PENDING) throw new ServiceException("Only a pending template can be approved.");
        t.setStatus(TemplateStatus.APPROVED);
        t.setApprovedBy(me.getId());
        t.setApprovedAt(LocalDateTime.now());
        templates.save(t);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.APPROVE)
                .tableName("certificate_templates").recordId(id)
                .oldValue(Map.of("status", "PENDING")).newValue(Map.of("status", "APPROVED"))
                .description("Template approved: " + t.getTemplateName() + " v" + t.getVersion()).build());
    }

    @Transactional
    public void retire(Integer id, ParishUserDetails me) {
        if (!perms.canAuthorise(me)) throw new AccessDeniedException("Only the Vicar retires templates");
        CertificateTemplate t = templates.findById(id).orElseThrow(() -> new NoSuchElementException("Template " + id + " not found"));
        if (t.getStatus() == TemplateStatus.RETIRED) return;
        String old = t.getStatus().name();
        t.setStatus(TemplateStatus.RETIRED);
        templates.save(t);
        audit.record(AuditEntry.builder().module(AuditModule.CERTIFICATES).action(AuditAction.UPDATE)
                .tableName("certificate_templates").recordId(id)
                .oldValue(Map.of("status", old)).newValue(Map.of("status", "RETIRED"))
                .description("Template retired: " + t.getTemplateName() + " v" + t.getVersion()).build());
    }

    private void requireView(ParishUserDetails me) {
        if (!perms.canView(me)) throw new AccessDeniedException("Not allowed to view templates");
    }
}
