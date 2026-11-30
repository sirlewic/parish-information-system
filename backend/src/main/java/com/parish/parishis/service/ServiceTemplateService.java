package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.entity.ServiceTemplate;
import com.parish.parishis.domain.entity.ServiceTemplateSlot;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.SlotKind;
import com.parish.parishis.repository.ScriptureReadingRepository;
import com.parish.parishis.repository.ServiceRepository;
import com.parish.parishis.repository.ServiceSongRepository;
import com.parish.parishis.repository.ServiceTemplateRepository;
import com.parish.parishis.repository.ServiceTemplateSlotRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.web.form.ReadingRow;
import com.parish.parishis.web.form.ServiceForm;
import com.parish.parishis.web.form.SongRow;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Service templates: the shape of a recurring service, saved once and reused.
 * A template keeps kind, start time, title and the LABELS of its reading and song slots.
 * Dates, passages, song titles and the collect are always entered fresh.
 */
@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class ServiceTemplateService {

    private final ServiceTemplateRepository templates;
    private final ServiceTemplateSlotRepository slots;
    private final ServiceRepository services;
    private final ScriptureReadingRepository readings;
    private final ServiceSongRepository songs;
    private final ServicePermissions permissions;
    private final AuditService audit;

    public record TemplateView(ServiceTemplate template, List<String> readingLabels, List<String> songSlots) {}

    @Transactional(readOnly = true)
    public List<ServiceTemplate> names() {
        return templates.findAllByOrderByTemplateName();
    }

    @Transactional(readOnly = true)
    public List<TemplateView> list() {
        return templates.findAllByOrderByTemplateName().stream().map(this::view).toList();
    }

    /** A new-service form filled in from a template; only the date (and what differs) is left to enter. */
    @Transactional(readOnly = true)
    public ServiceForm prefill(Integer templateId) {
        ServiceTemplate t = templates.findById(templateId)
                .orElseThrow(() -> new NoSuchElementException("Template " + templateId + " not found"));
        ServiceForm f = new ServiceForm();
        f.setServiceType(t.getServiceType());
        f.setStartTime(t.getStartTime());
        f.setTitle(t.getTitle());
        for (ServiceTemplateSlot s : slots.findByTemplateIdOrderBySlotKindAscSequenceNoAsc(templateId)) {
            if (s.getSlotKind() == SlotKind.READING) {
                ReadingRow r = new ReadingRow();
                r.setLabel(s.getSlotLabel());
                f.getReadingRows().add(r);
            } else {
                SongRow r = new SongRow();
                r.setSlot(s.getSlotLabel());
                f.getSongRows().add(r);
            }
        }
        return f;
    }

    @Transactional
    public ServiceTemplate saveFromService(Integer serviceId, String name, ParishUserDetails me) {
        requireDefine(me);
        String clean = name == null ? "" : name.trim();
        if (clean.isEmpty()) {
            throw new ServiceException("Give the template a name.");
        }
        if (templates.findByTemplateNameIgnoreCase(clean).isPresent()) {
            throw new ServiceException("A template called \"" + clean + "\" already exists. Choose another name or delete the old one first.");
        }
        Service s = services.findById(serviceId)
                .orElseThrow(() -> new NoSuchElementException("Service " + serviceId + " not found"));

        ServiceTemplate t = new ServiceTemplate();
        t.setTemplateName(clean);
        t.setServiceType(s.getServiceType());
        t.setStartTime(s.getStartTime());
        t.setTitle(s.getTitle());
        t.setCreatedBy(me.getId());
        t = templates.save(t);

        int seq = 0;
        for (var r : readings.findByServiceIdOrderBySequenceNo(serviceId)) {
            slots.save(slot(t.getId(), SlotKind.READING, r.getReadingLabel(), ++seq));
        }
        seq = 0;
        for (var song : songs.findByServiceIdOrderBySequenceNo(serviceId)) {
            slots.save(slot(t.getId(), SlotKind.SONG, song.getServiceSlot(), ++seq));
        }

        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.CREATE)
                .tableName("service_templates").recordId(t.getId())
                .newValue(Map.of("template_name", clean, "service_type", t.getServiceType(), "from_service_id", serviceId))
                .description("Template saved: " + clean).build());
        return t;
    }

    @Transactional
    public void delete(Integer templateId, ParishUserDetails me) {
        requireDefine(me);
        ServiceTemplate t = templates.findById(templateId)
                .orElseThrow(() -> new NoSuchElementException("Template " + templateId + " not found"));
        slots.deleteByTemplateId(templateId);
        templates.delete(t);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.DELETE)
                .tableName("service_templates").recordId(templateId)
                .oldValue(Map.of("template_name", t.getTemplateName()))
                .description("Template deleted: " + t.getTemplateName()).build());
    }

    // ------------------------------------------------------------------

    private TemplateView view(ServiceTemplate t) {
        List<ServiceTemplateSlot> all = slots.findByTemplateIdOrderBySlotKindAscSequenceNoAsc(t.getId());
        return new TemplateView(t,
                all.stream().filter(s -> s.getSlotKind() == SlotKind.READING).map(ServiceTemplateSlot::getSlotLabel).toList(),
                all.stream().filter(s -> s.getSlotKind() == SlotKind.SONG).map(ServiceTemplateSlot::getSlotLabel).toList());
    }

    private static ServiceTemplateSlot slot(Integer templateId, SlotKind kind, String label, int seq) {
        ServiceTemplateSlot s = new ServiceTemplateSlot();
        s.setTemplateId(templateId);
        s.setSlotKind(kind);
        s.setSlotLabel(label.length() > 50 ? label.substring(0, 50) : label);
        s.setSequenceNo(seq);
        return s;
    }

    private void requireDefine(ParishUserDetails me) {
        if (!permissions.canDefine(me)) {
            throw new AccessDeniedException("Not allowed to manage templates");
        }
    }
}
