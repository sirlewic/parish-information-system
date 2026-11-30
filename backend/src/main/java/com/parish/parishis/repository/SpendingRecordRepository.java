package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface SpendingRecordRepository extends JpaRepository<SpendingRecord, Integer> {

    List<SpendingRecord> findBySpendDateBetweenOrderBySpendDateDesc(LocalDate from, LocalDate to);
}
