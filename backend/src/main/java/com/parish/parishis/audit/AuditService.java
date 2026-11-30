package com.parish.parishis.audit;

import com.parish.parishis.domain.entity.AuditLog;
import com.parish.parishis.repository.AuditLogRepository;
import com.parish.parishis.security.ParishUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The single writer of audit_log.
 *
 * record()            joins the caller's transaction, so a change that rolls back leaves no audit row.
 * recordIndependent() always commits on its own; use it for sign-in events and refused actions,
 *                     which must be kept even though nothing else was saved.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository logs;
    private final JsonMapper json;

    @Transactional
    public void record(AuditEntry e) {
        write(e);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependent(AuditEntry e) {
        write(e);
    }

    private void write(AuditEntry e) {
        Integer actor = e.actorUserId() != null ? e.actorUserId() : currentUserId();
        logs.save(AuditLog.of(
                actor,
                e.affectedUserId(),
                e.module(),
                e.action(),
                e.tableName(),
                e.recordId(),
                toJson(e.oldValue()),
                toJson(e.newValue()),
                clip(e.description(), 255),
                clientIp()));
    }

    /** Password material never goes into the log, whatever the caller passes. */
    private String toJson(Map<String, Object> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        Map<String, Object> safe = new LinkedHashMap<>();
        values.forEach((k, v) -> {
            if (!k.toLowerCase().contains("password")) {
                safe.put(k, v);
            }
        });
        return json.writeValueAsString(safe);
    }

    private static Integer currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof ParishUserDetails p ? p.getId() : null;
    }

    private static String clientIp() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            return clip(req.getRemoteAddr(), 45);
        }
        return null;
    }

    private static String clip(String s, int max) {
        if (s == null) {
            return null;
        }
        String clean = s.replaceAll("[\\p{Cntrl}]", " ");
        return clean.length() <= max ? clean : clean.substring(0, max);
    }
}
