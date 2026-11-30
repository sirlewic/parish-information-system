package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.Certificate;
import com.parish.parishis.domain.entity.CertificateDocument;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.DocType;
import com.parish.parishis.repository.CertificateDocumentRepository;
import com.parish.parishis.repository.CertificateRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.storage.FileStorageService;
import com.parish.parishis.storage.StorageCategory;
import com.parish.parishis.storage.StoredFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * The pattern every upload follows: write the file, write one metadata row, write one audit row,
 * all in one transaction. Certificate templates and notice images use the same three steps.
 *
 * Uploading a new FINAL_COPY or SUPPORTING file never replaces the old one; it becomes the next version_no.
 * It does not change the certificate's status; that belongs to the issuing workflow.
 */
@Service
@RequiredArgsConstructor
public class CertificateDocumentService {

    private final CertificateRepository certificates;
    private final CertificateDocumentRepository documents;
    private final FileStorageService storage;
    private final AuditService audit;

    @Transactional
    public CertificateDocument upload(Integer certificateId, DocType type, String description,
                                      MultipartFile file, ParishUserDetails by) {
        Certificate cert = certificates.findById(certificateId)
                .orElseThrow(() -> new NoSuchElementException("Certificate " + certificateId + " not found"));

        StoredFile stored = storage.store(file, StorageCategory.CERTIFICATE_DOCUMENTS);

        CertificateDocument d = new CertificateDocument();
        d.setCertificate(cert);
        d.setDocType(type);
        d.setDescription(description == null || description.isBlank() ? null : description.trim());
        d.setFilePath(stored.relativePath());
        d.setOriginalName(stored.originalName());
        d.setFileType(stored.fileType());
        d.setFileSize(stored.sizeBytes());
        d.setSha256(stored.sha256());
        d.setVersionNo(documents.maxVersion(certificateId, type) + 1);
        d.setUploadedBy(by.getId());
        d = documents.save(d);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("certificate_id", certificateId);
        after.put("doc_type", type.name());
        after.put("version_no", d.getVersionNo());
        after.put("original_name", d.getOriginalName());
        after.put("file_size", d.getFileSize());
        after.put("sha256", d.getSha256());
        audit.record(AuditEntry.builder()
                .module(AuditModule.CERTIFICATES).action(AuditAction.UPLOAD)
                .tableName("certificate_documents").recordId(d.getId())
                .newValue(after)
                .description("Uploaded " + type + " v" + d.getVersionNo() + " for certificate " + cert.getCertificateNo())
                .build());
        return d;
    }
}
