package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.ScriptureReading;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ScriptureReadingRepository extends JpaRepository<ScriptureReading, Integer> {

    List<ScriptureReading> findByServiceIdOrderBySequenceNo(Integer serviceId);

    @Query("select coalesce(max(r.sequenceNo), 0) from ScriptureReading r where r.service.id = :sid")
    int maxSequence(@Param("sid") Integer serviceId);
}
