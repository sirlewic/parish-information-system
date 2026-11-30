package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.AuditRoleScope;
import com.parish.parishis.domain.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditRoleScopeRepository extends JpaRepository<AuditRoleScope, AuditRoleScope.Key> {
    List<AuditRoleScope> findByRole(Role role);
}
