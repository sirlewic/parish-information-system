package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.Certificate;
import com.parish.parishis.domain.enums.CertificateStatus;
import com.parish.parishis.domain.enums.CertificateType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CertificateRepository extends JpaRepository<Certificate, Integer> {

    Optional<Certificate> findByCertificateNo(String certificateNo);

    long countByCertificateType(CertificateType type);

    long countByStatus(CertificateStatus status);

    boolean existsByBaptismId(Integer baptismId);

    boolean existsByConfirmationId(Integer confirmationId);

    /** The list page: one query that brings the period and the record along, newest first. */
    @Query("""
            select c from Certificate c
            join fetch c.period
            left join fetch c.baptism
            left join fetch c.confirmation
            order by c.id desc""")
    List<Certificate> findAllForList();

    @Query("""
            select c from Certificate c
            join fetch c.period
            left join fetch c.baptism
            left join fetch c.confirmation
            where c.status = :status
            order by c.id desc""")
    List<Certificate> findByStatusForList(@Param("status") CertificateStatus status);
}
