package com.parish.parishis.service;

import com.parish.parishis.domain.entity.PersonalNote;
import com.parish.parishis.domain.enums.ServiceStatus;
import com.parish.parishis.repository.PersonalNoteRepository;
import com.parish.parishis.repository.ServiceRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.web.form.NoteForm;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * Private notes for any signed-in account holder. A note belongs to one user and nobody else can read, change or delete it:
 * every query is filtered by the signed-in user's id. Notes are personal, so they are not written to the audit log.
 */
@Service
@RequiredArgsConstructor
public class PersonalNoteService {

    /** A note as the page shows it. */
    public record Row(Integer id, String text, Integer serviceId, String serviceTitle, LocalDateTime updatedAt) {}

    /** A service a note can be linked to. */
    public record ServiceChoice(Integer id, String label) {}

    private static final int SERVICE_CHOICES = 40;

    private final PersonalNoteRepository notes;
    private final ServiceRepository services;

    @Transactional(readOnly = true)
    public List<Row> mine(ParishUserDetails me) {
        return notes.findOwnedBy(me.getId()).stream().map(PersonalNoteService::row).toList();
    }

    @Transactional(readOnly = true)
    public Row get(Integer id, ParishUserDetails me) {
        return row(owned(id, me));
    }

    @Transactional(readOnly = true)
    public NoteForm form(Integer id, ParishUserDetails me) {
        PersonalNote n = owned(id, me);
        NoteForm f = new NoteForm();
        f.setNoteText(n.getNoteText());
        f.setServiceId(n.getService() == null ? null : n.getService().getId());
        return f;
    }

    /**
     * The latest published services, for the "about which service?" choice.
     * keep is the service a note is already linked to; it is always offered, even if it is older than the latest ones.
     */
    @Transactional(readOnly = true)
    public List<ServiceChoice> serviceChoices(Integer keep) {
        List<ServiceChoice> list = new ArrayList<>(
                services.searchPublished("", "", 0, PageRequest.of(0, SERVICE_CHOICES)).getContent().stream()
                        .map(s -> new ServiceChoice(s.getId(), s.getServiceDate() + " · " + s.getTitle()))
                        .toList());
        if (keep != null && list.stream().noneMatch(c -> c.id().equals(keep))) {
            services.findById(keep).ifPresent(s -> list.add(new ServiceChoice(s.getId(), s.getServiceDate() + " · " + s.getTitle())));
        }
        return list;
    }

    @Transactional
    public void create(NoteForm f, ParishUserDetails me) {
        PersonalNote n = new PersonalNote();
        n.setUserId(me.getId());
        apply(n, f);
        notes.save(n);
    }

    @Transactional
    public void update(Integer id, NoteForm f, ParishUserDetails me) {
        PersonalNote n = owned(id, me);
        apply(n, f);
        notes.save(n);
    }

    @Transactional
    public void delete(Integer id, ParishUserDetails me) {
        notes.delete(owned(id, me));
    }

    // ------------------------------------------------------------------

    private PersonalNote owned(Integer id, ParishUserDetails me) {
        return notes.findOwned(id, me.getId()).orElseThrow(() -> new NoSuchElementException("Note " + id + " not found"));
    }

    private void apply(PersonalNote n, NoteForm f) {
        n.setNoteText(f.getNoteText().trim());
        if (f.getServiceId() == null) {
            n.setService(null);
            return;
        }
        n.setService(services.findById(f.getServiceId())
                .filter(s -> s.getStatus() == ServiceStatus.PUBLISHED)
                .orElseThrow(() -> new ServiceException("Choose one of the services in the list.")));
    }

    private static Row row(PersonalNote n) {
        return new Row(n.getId(), n.getNoteText(),
                n.getService() == null ? null : n.getService().getId(),
                n.getService() == null ? null : n.getService().getTitle(),
                n.getUpdatedAt());
    }
}
