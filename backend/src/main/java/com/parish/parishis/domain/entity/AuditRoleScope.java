package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "audit_role_scope")
@IdClass(AuditRoleScope.Key.class)
@Getter
@NoArgsConstructor
public class AuditRoleScope {

    public record Key(Role role, AuditModule module) {}

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, columnDefinition = "enum")
    private Role role;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "module", nullable = false, columnDefinition = "enum")
    private AuditModule module;
}
