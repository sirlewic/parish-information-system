package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import com.parish.parishis.domain.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CertificateDocumentRepository extends JpaRepository<CertificateDocument, Integer> {

    List<CertificateDocument> findByCertificateIdOrderByDocTypeAscVersionNoDesc(Integer certificateId);

    @Query("select coalesce(max(d.versionNo), 0) from CertificateDocument d where d.certificate.id = :cid and d.docType = :type")
    int maxVersion(@Param("cid") Integer certificateId, @Param("type") DocType type);
}
