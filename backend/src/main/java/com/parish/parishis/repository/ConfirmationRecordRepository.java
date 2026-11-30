package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConfirmationRecordRepository extends JpaRepository<ConfirmationRecord, Integer> {

    Optional<ConfirmationRecord> findByRegisterNo(String registerNo);

    List<ConfirmationRecord> findByFullNameContainingIgnoreCaseOrderByConfirmationDateDesc(String name);
    List<ConfirmationRecord> findTop100ByOrderByConfirmationDateDesc();
}
