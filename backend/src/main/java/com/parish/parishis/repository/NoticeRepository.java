package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import com.parish.parishis.domain.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface NoticeRepository extends JpaRepository<Notice, Integer> {

    @Query("select n from Notice n where n.visibility in :levels and :today between n.startDate and n.endDate order by n.startDate desc")
    List<Notice> findActive(@Param("levels") Collection<NoticeVisibility> levels, @Param("today") LocalDate today);

    /** Everything, newest first, for the staff screen (including expired notices). */
    List<Notice> findAllByOrderByStartDateDescIdDesc();

    long countByVisibilityInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Collection<NoticeVisibility> levels, LocalDate today1, LocalDate today2);
}
