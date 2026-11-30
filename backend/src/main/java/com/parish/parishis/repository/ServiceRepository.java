package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.enums.ServiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ServiceRepository extends JpaRepository<Service, Integer> {

    /**
     * Public list with filters. "No filter" is passed as '' (text) or 0 (year) instead of null,
     * which keeps the query simple and avoids null-typing problems.
     */
    @Query("""
           select s from Service s
           where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED
             and (:q = '' or lower(s.title) like lower(concat('%', :q, '%'))
                          or lower(coalesce(s.liturgicalName, '')) like lower(concat('%', :q, '%')))
             and (:type = '' or s.serviceType = :type)
             and (:year = 0 or year(s.serviceDate) = :year)
           order by s.serviceDate desc, s.startTime desc
           """)
    Page<Service> searchPublished(@Param("q") String q, @Param("type") String type,
                                  @Param("year") int year, Pageable pageable);

    @Query("select distinct s.serviceType from Service s where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED order by s.serviceType")
    List<String> publishedTypes();

    @Query("select distinct year(s.serviceDate) from Service s where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED order by 1 desc")
    List<Integer> publishedYears();

    /** Staff list: every status, newest first. */
    Page<Service> findAllByOrderByServiceDateDescStartTimeDesc(Pageable pageable);

    /** The next published services from today, for the landing page. */
    List<Service> findTop5ByStatusAndServiceDateGreaterThanEqualOrderByServiceDateAscStartTimeAsc(
            ServiceStatus status, LocalDate from);

    /** Published services in a date range, in time order. Several per day are normal. */
    @Query("""
           select s from Service s
           where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED
             and s.serviceDate between :from and :to
           order by s.serviceDate, s.startTime
           """)
    List<Service> findPublishedBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select min(s.serviceDate) from Service s where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED")
    LocalDate firstPublishedDate();

    @Query("select max(s.serviceDate) from Service s where s.status = com.parish.parishis.domain.enums.ServiceStatus.PUBLISHED")
    LocalDate lastPublishedDate();
}
