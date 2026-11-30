package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.ServiceTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ServiceTemplateRepository extends JpaRepository<ServiceTemplate, Integer> {

    List<ServiceTemplate> findAllByOrderByTemplateName();

    Optional<ServiceTemplate> findByTemplateNameIgnoreCase(String name);
}
