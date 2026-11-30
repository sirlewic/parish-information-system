package com.parish.parishis.audit;

import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;

import java.time.LocalDateTime;

/** What a screen is allowed to show. oldValue/newValue are null for roles that may not see record content. */
public record AuditView(
        Integer id,
        LocalDateTime at,
        String actorName,
        String affectedName,
        AuditModule module,
        AuditAction action,
        String tableName,
        Integer recordId,
        String description,
        String oldValue,
        String newValue,
        String ipAddress) {
}
