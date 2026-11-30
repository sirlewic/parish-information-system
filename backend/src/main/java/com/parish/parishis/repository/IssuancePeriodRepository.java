package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.IssuancePeriod;
import com.parish.parishis.domain.enums.CertificateType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IssuancePeriodRepository extends JpaRepository<IssuancePeriod, Integer> {

    @Query("select p from IssuancePeriod p where p.certificateType = :type and :today between p.startDate and p.endDate")
    Optional<IssuancePeriod> findOpen(@Param("type") CertificateType type, @Param("today") LocalDate today);

    @Query("select p from IssuancePeriod p where p.certificateType = :type and p.startDate <= :end and p.endDate >= :start")
    List<IssuancePeriod> findOverlapping(@Param("type") CertificateType type, @Param("start") LocalDate start, @Param("end") LocalDate end);

    /** The periods page: the template comes along so the page can show its name. */
    @Query("select p from IssuancePeriod p join fetch p.template order by p.startDate desc")
    List<IssuancePeriod> findAllWithTemplate();
}
