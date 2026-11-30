package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WeeklyCollectionRepository extends JpaRepository<WeeklyCollection, Integer> {

    Optional<WeeklyCollection> findByWeekStartDate(LocalDate weekStartDate);

    List<WeeklyCollection> findAllByOrderByWeekStartDateDesc();

    List<WeeklyCollection> findByWeekStartDateBetweenOrderByWeekStartDateDesc(LocalDate from, LocalDate to);
}
