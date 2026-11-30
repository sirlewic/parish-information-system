package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.ScriptureReading;
import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.entity.ServiceSong;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.domain.enums.ServiceStatus;
import com.parish.parishis.repository.ScriptureReadingRepository;
import com.parish.parishis.repository.ServiceRepository;
import com.parish.parishis.repository.ServiceSongRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.web.form.ReadingForm;
import com.parish.parishis.web.form.ReadingRow;
import com.parish.parishis.web.form.ServiceForm;
import com.parish.parishis.web.form.SongForm;
import com.parish.parishis.web.form.SongRow;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

/**
 * Creating and editing a service order: details, readings, songs, publishing.
 * Every change checks ServicePermissions here, not only in the controller, and writes an audit row.
 * (Named ServiceOrderService because "Service" is the entity for the services table.)
 */
@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class ServiceOrderService {

    private final ServiceRepository services;
    private final ScriptureReadingRepository readings;
    private final ServiceSongRepository songs;
    private final ServicePermissions permissions;
    private final AuditService audit;

    // ---------------------------------------------------------------- the service itself

    @Transactional
    public Service create(ServiceForm f, ParishUserDetails me) {
        requireDefine(me);
        Service s = new Service();
        apply(s, f);
        s.setStatus(ServiceStatus.DRAFT);
        s.setCreatedBy(me.getId());
        s = services.save(s);
        int added = addRows(s, f, me);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.CREATE)
                .tableName("services").recordId(s.getId())
                .newValue(snapshot(s))
                .description("Service created: " + s.getTitle() + (added > 0 ? " (" + added + " readings/songs filled in)" : "")).build());
        return s;
    }

    @Transactional
    public Service update(Integer id, ServiceForm f, ParishUserDetails me) {
        requireDefine(me);
        Service s = load(id);
        requireOpen(s);
        Map<String, Object> before = snapshot(s);
        apply(s, f);
        s = services.save(s);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.UPDATE)
                .tableName("services").recordId(s.getId())
                .oldValue(before).newValue(snapshot(s)).description("Service updated: " + s.getTitle()).build());
        return s;
    }

    @Transactional
    public void setPublished(Integer id, boolean published, ParishUserDetails me) {
        requirePublish(me);
        Service s = load(id);
        requireOpen(s);
        ServiceStatus target = published ? ServiceStatus.PUBLISHED : ServiceStatus.DRAFT;
        if (s.getStatus() == target) {
            return;
        }
        Map<String, Object> before = Map.of("status", s.getStatus().name());
        s.setStatus(target);
        services.save(s);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(published ? AuditAction.APPROVE : AuditAction.UPDATE)
                .tableName("services").recordId(s.getId())
                .oldValue(before).newValue(Map.of("status", target.name()))
                .description((published ? "Published: " : "Unpublished: ") + s.getTitle()).build());
    }

    @Transactional(readOnly = true)
    public Service load(Integer id) {
        return services.findById(id).orElseThrow(() -> new NoSuchElementException("Service " + id + " not found"));
    }

    // ---------------------------------------------------------------- readings

    @Transactional
    public void addReading(Integer serviceId, ReadingForm f, ParishUserDetails me) {
        requireDefine(me);
        Service s = load(serviceId);
        requireOpen(s);
        ScriptureReading r = new ScriptureReading();
        r.setService(s);
        r.setReadingLabel(f.getReadingLabel().trim());
        r.setBookReference(f.getBookReference().trim());
        r.setSequenceNo(readings.maxSequence(serviceId) + 1);
        r = readings.save(r);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.CREATE)
                .tableName("scripture_readings").recordId(r.getId())
                .newValue(Map.of("service_id", serviceId, "label", r.getReadingLabel(), "reference", r.getBookReference()))
                .description("Reading added to " + s.getTitle()).build());
    }

    @Transactional
    public Integer deleteReading(Integer readingId, ParishUserDetails me) {
        requireDefine(me);
        ScriptureReading r = readings.findById(readingId).orElseThrow();
        requireOpen(r.getService());
        Integer serviceId = r.getService().getId();
        readings.delete(r);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.DELETE)
                .tableName("scripture_readings").recordId(readingId)
                .oldValue(Map.of("service_id", serviceId, "label", r.getReadingLabel(), "reference", r.getBookReference()))
                .description("Reading removed").build());
        return serviceId;
    }

    @Transactional
    public Integer moveReading(Integer readingId, boolean up, ParishUserDetails me) {
        requireDefine(me);
        ScriptureReading r = readings.findById(readingId).orElseThrow();
        requireOpen(r.getService());
        Integer serviceId = r.getService().getId();
        List<ScriptureReading> all = readings.findByServiceIdOrderBySequenceNo(serviceId);
        int i = indexOf(all, r.getId());
        int j = up ? i - 1 : i + 1;
        if (j >= 0 && j < all.size()) {
            int a = all.get(i).getSequenceNo();
            all.get(i).setSequenceNo(all.get(j).getSequenceNo());
            all.get(j).setSequenceNo(a);
            readings.saveAll(List.of(all.get(i), all.get(j)));
        }
        return serviceId;
    }

    // ---------------------------------------------------------------- songs

    @Transactional
    public void addSong(Integer serviceId, SongForm f, ParishUserDetails me) {
        requireSongs(me);
        Service s = load(serviceId);
        requireOpen(s);
        ServiceSong song = new ServiceSong();
        song.setService(s);
        song.setSongTitle(f.getSongTitle().trim());
        song.setHymnNumber(f.getHymnNumber() == null || f.getHymnNumber().isBlank() ? null : f.getHymnNumber().trim());
        song.setServiceSlot(f.getServiceSlot().trim());
        song.setSequenceNo(songs.maxSequence(serviceId) + 1);
        song.setEnteredBy(me.getId());
        song = songs.save(song);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.CREATE)
                .tableName("service_songs").recordId(song.getId())
                .newValue(Map.of("service_id", serviceId, "title", song.getSongTitle(), "slot", song.getServiceSlot()))
                .description("Song added to " + s.getTitle()).build());
    }

    @Transactional
    public Integer deleteSong(Integer songId, ParishUserDetails me) {
        requireSongs(me);
        ServiceSong song = songs.findById(songId).orElseThrow();
        requireOpen(song.getService());
        Integer serviceId = song.getService().getId();
        songs.delete(song);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.DELETE)
                .tableName("service_songs").recordId(songId)
                .oldValue(Map.of("service_id", serviceId, "title", song.getSongTitle(), "slot", song.getServiceSlot()))
                .description("Song removed").build());
        return serviceId;
    }

    @Transactional
    public Integer moveSong(Integer songId, boolean up, ParishUserDetails me) {
        requireSongs(me);
        ServiceSong song = songs.findById(songId).orElseThrow();
        requireOpen(song.getService());
        Integer serviceId = song.getService().getId();
        List<ServiceSong> all = songs.findByServiceIdOrderBySequenceNo(serviceId);
        int i = -1;
        for (int k = 0; k < all.size(); k++) {
            if (all.get(k).getId().equals(songId)) i = k;
        }
        int j = up ? i - 1 : i + 1;
        if (i >= 0 && j >= 0 && j < all.size()) {
            int a = all.get(i).getSequenceNo();
            all.get(i).setSequenceNo(all.get(j).getSequenceNo());
            all.get(j).setSequenceNo(a);
            songs.saveAll(List.of(all.get(i), all.get(j)));
        }
        return serviceId;
    }

    // ---------------------------------------------------------------- helpers

    /** Editing closes EDIT_DAYS after the service date (see ServicePermissions.isLocked). */
    private void requireOpen(Service s) {
        if (permissions.isLocked(s)) {
            throw new AccessDeniedException("Editing is closed for this service. The Vicar can reopen it.");
        }
    }

    /** Vicar only. Reopens a closed service for another EDIT_DAYS days. */
    @Transactional
    public void reopen(Integer id, ParishUserDetails me) {
        if (me.getRole() != Role.VICAR) {
            throw new AccessDeniedException("Only the Vicar can reopen a closed service");
        }
        Service s = load(id);
        s.setReopenedUntil(LocalDateTime.now().plusDays(ServicePermissions.EDIT_DAYS));
        services.save(s);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.UPDATE)
                .tableName("services").recordId(s.getId())
                .description("Editing reopened for " + ServicePermissions.EDIT_DAYS + " days: " + s.getTitle()).build());
    }

    /** Called when the Media team downloads the run sheet. Logged, and shown on the service as "Run sheet taken". */
    @Transactional
    public void markRunSheetTaken(Integer id, ParishUserDetails me) {
        Service s = load(id);
        s.setRunSheetTakenAt(LocalDateTime.now());
        s.setRunSheetTakenBy(me.getId());
        services.save(s);
        audit.record(AuditEntry.builder()
                .module(AuditModule.SERVICES).action(AuditAction.PRINT)
                .tableName("services").recordId(s.getId())
                .description("Run sheet downloaded: " + s.getTitle()).build());
    }

    private void requireDefine(ParishUserDetails me) {
        if (!permissions.canDefine(me)) {
            throw new AccessDeniedException("Not allowed to define services right now");
        }
    }

    private void requirePublish(ParishUserDetails me) {
        if (!permissions.canPublish(me)) {
            throw new AccessDeniedException("Not allowed to publish services right now");
        }
    }

    /** Saves the readings and songs filled in on the new-service page. Blank rows are skipped. */
    private int addRows(Service s, ServiceForm f, ParishUserDetails me) {
        int count = 0;
        int seq = 0;
        for (ReadingRow row : f.getReadingRows()) {
            if (row.getPassage() == null || row.getPassage().isBlank()) continue;
            ScriptureReading r = new ScriptureReading();
            r.setService(s);
            r.setReadingLabel(row.getLabel() == null || row.getLabel().isBlank() ? "Reading" : row.getLabel().trim());
            r.setBookReference(row.getPassage().trim());
            r.setSequenceNo(++seq);
            readings.save(r);
            count++;
        }
        seq = 0;
        for (SongRow row : f.getSongRows()) {
            if (row.getTitle() == null || row.getTitle().isBlank()) continue;
            ServiceSong song = new ServiceSong();
            song.setService(s);
            song.setSongTitle(row.getTitle().trim());
            song.setHymnNumber(row.getHymn() == null || row.getHymn().isBlank() ? null : row.getHymn().trim());
            song.setServiceSlot(row.getSlot() == null || row.getSlot().isBlank() ? "Song" : row.getSlot().trim());
            song.setSequenceNo(++seq);
            song.setEnteredBy(me.getId());
            songs.save(song);
            count++;
        }
        return count;
    }

    private void requireSongs(ParishUserDetails me) {
        if (!permissions.canEnterSongs(me)) {
            throw new AccessDeniedException("Not allowed to enter songs");
        }
    }

    private static int indexOf(List<ScriptureReading> all, Integer id) {
        for (int k = 0; k < all.size(); k++) {
            if (all.get(k).getId().equals(id)) return k;
        }
        return -1;
    }

    private static void apply(Service s, ServiceForm f) {
        s.setServiceDate(f.getServiceDate());
        s.setStartTime(f.getStartTime());
        s.setServiceType(f.getServiceType().trim());
        s.setTitle(f.getTitle().trim());
        s.setLiturgicalName(blank(f.getLiturgicalName()));
        s.setCollectOfDay(blank(f.getCollectOfDay()));
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static Map<String, Object> snapshot(Service s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("service_date", String.valueOf(s.getServiceDate()));
        m.put("start_time", String.valueOf(s.getStartTime()));
        m.put("service_type", s.getServiceType());
        m.put("title", s.getTitle());
        m.put("liturgical_name", s.getLiturgicalName());
        m.put("status", s.getStatus().name());
        return m;
    }
}
