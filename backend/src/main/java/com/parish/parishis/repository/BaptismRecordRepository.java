package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BaptismRecordRepository extends JpaRepository<BaptismRecord, Integer> {

    Optional<BaptismRecord> findByRegisterNo(String registerNo);

    List<BaptismRecord> findByFullNameContainingIgnoreCaseOrderByBaptismDateDesc(String name);
    List<BaptismRecord> findTop100ByOrderByBaptismDateDesc();
}
