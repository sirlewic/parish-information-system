package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.ServiceTemplateSlot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ServiceTemplateSlotRepository extends JpaRepository<ServiceTemplateSlot, Integer> {

    List<ServiceTemplateSlot> findByTemplateIdOrderBySlotKindAscSequenceNoAsc(Integer templateId);

    void deleteByTemplateId(Integer templateId);
}
