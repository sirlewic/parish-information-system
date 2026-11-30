package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SacramentSponsorRepository extends JpaRepository<SacramentSponsor, Integer> {

    List<SacramentSponsor> findByBaptismIdOrderBySequenceNo(Integer baptismId);
    void deleteByBaptismId(Integer baptismId);
}
