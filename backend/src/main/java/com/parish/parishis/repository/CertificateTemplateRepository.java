package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.CertificateTemplate;
import com.parish.parishis.domain.enums.CertificateType;
import com.parish.parishis.domain.enums.TemplateStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CertificateTemplateRepository extends JpaRepository<CertificateTemplate, Integer> {

    List<CertificateTemplate> findByCertificateTypeAndStatusOrderByUploadedAtDesc(CertificateType type, TemplateStatus status);

    List<CertificateTemplate> findAllByOrderByUploadedAtDesc();

    boolean existsByCertificateTypeAndTemplateNameIgnoreCaseAndVersion(CertificateType type, String templateName, String version);
}
