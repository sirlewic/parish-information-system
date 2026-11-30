package com.parish.parishis.audit;

import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import lombok.Builder;

import java.util.Map;

/**
 * What to record. Actor and IP are filled in by AuditService from the current request
 * unless set here (login events set the actor explicitly).
 */
@Builder
public record AuditEntry(
        AuditModule module,
        AuditAction action,
        String tableName,
        Integer recordId,
        Map<String, Object> oldValue,
        Map<String, Object> newValue,
        String description,
        Integer actorUserId,
        Integer affectedUserId) {
}
