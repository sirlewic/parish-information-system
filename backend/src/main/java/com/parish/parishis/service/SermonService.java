package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.Sermon;
import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.repository.SermonRepository;
import com.parish.parishis.repository.ServiceRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.web.form.SermonForm;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * One sermon per service (the sermons table has a unique service_id). Saving again edits it.
 */
@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class SermonService {

    private final SermonRepository sermons;
    private final ServiceRepository services;
    private final ServicePermissions permissions;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public Optional<Sermon> find(Integer serviceId) {
        return sermons.findByServiceId(serviceId);
    }

    @Transactional
    public void save(Integer serviceId, SermonForm f, ParishUserDetails me) {
        if (!permissions.canEditSermon(me)) {
            throw new AccessDeniedException("Not allowed to edit sermon notes");
        }
        Service s = services.findById(serviceId)
                .orElseThrow(() -> new NoSuchElementException("Service " + serviceId + " not found"));
        if (permissions.isLocked(s)) {
            throw new AccessDeniedException("Editing is closed for this service. The Vicar can reopen it.");
        }

        Optional<Sermon> existing = sermons.findByServiceId(serviceId);
        Sermon v = existing.orElseGet(Sermon::new);
        Map<String, Object> before = existing.map(SermonService::snapshot).orElse(null);

        v.setService(s);
        v.setSermonTitle(f.getSermonTitle().trim());
        v.setPreacher(blank(f.getPreacher()));
        v.setNotes(blank(f.getNotes()));
        v.setNotesAddedBy(me.getId());       // the last person to save the notes
        v = sermons.save(v);

        audit.record(AuditEntry.builder()
                .module(AuditModule.SERMONS).action(existing.isPresent() ? AuditAction.UPDATE : AuditAction.CREATE)
                .tableName("sermons").recordId(v.getId())
                .oldValue(before).newValue(snapshot(v))
                .description((existing.isPresent() ? "Sermon notes updated: " : "Sermon notes added: ") + v.getSermonTitle()).build());
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static Map<String, Object> snapshot(Sermon v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("sermon_title", v.getSermonTitle());
        m.put("preacher", v.getPreacher());
        m.put("notes", v.getNotes());
        return m;
    }
}
