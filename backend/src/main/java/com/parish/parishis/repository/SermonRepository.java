package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.Sermon;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SermonRepository extends JpaRepository<Sermon, Integer> {

    Optional<Sermon> findByServiceId(Integer serviceId);

    /** Sermons of published services in a date range. The service is fetched in the same query. */
    @Query("""
           select v from Sermon v join fetch v.service s
           where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED
             and s.serviceDate between :from and :to
           order by s.serviceDate, s.startTime
           """)
    List<Sermon> findPublishedBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select min(s.serviceDate) from Sermon v join v.service s where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED")
    LocalDate firstPublishedDate();

    @Query("select max(s.serviceDate) from Sermon v join v.service s where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED")
    LocalDate lastPublishedDate();

    /** Newest first. Ask for page size 1 to get the most recent sermon of a published service. */
    @Query("""
           select v from Sermon v join fetch v.service s
           where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED
           order by s.serviceDate desc, s.startTime desc, v.id desc
           """)
    List<Sermon> findLatestPublished(Pageable page);
}
