package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.Notice;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.NoticeVisibility;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.repository.NoticeRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.storage.FileStorageService;
import com.parish.parishis.storage.StorageCategory;
import com.parish.parishis.storage.StoredFile;
import com.parish.parishis.web.form.NoticeForm;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/**
 * Notices and who sees them.
 * <p>
 * - Post, edit, delete: Vicar, Curate, Secretary (change canManage below to change this).
 * - PUBLIC: everyone, signed in or not. MEMBERS_ONLY: verified members and all staff. STAFF_ONLY: staff.
 * - A notice shows from its start date to its end date, both days included.
 */
@Service
@RequiredArgsConstructor
public class NoticeService {

    private static final Set<Role> MANAGERS = EnumSet.of(Role.VICAR, Role.CURATE, Role.SECRETARY);
    private static final Set<Role> STAFF = EnumSet.of(Role.VICAR, Role.CURATE, Role.SECRETARY,
            Role.PRAISE_TEAM, Role.MEDIA_TEAM);     // IT Admin sees no parish content (least privilege)

    /**
     * Roles that may download notice pictures and the text list (for projection in church).
     */
    private static final Set<Role> DOWNLOADERS = EnumSet.of(Role.MEDIA_TEAM, Role.VICAR, Role.CURATE, Role.SECRETARY);
    private final NoticeRepository notices;
    private final FileStorageService files;
    private final AuditService audit;

    public boolean canDownload(ParishUserDetails me) {
        return me != null && DOWNLOADERS.contains(me.getRole());
    }

    /**
     * Written to the audit log whenever a notice picture is downloaded.
     */
    public void logDownload(Notice n, ParishUserDetails me) {
        audit.record(AuditEntry.builder().module(AuditModule.NOTICES).action(AuditAction.PRINT)
                .tableName("notices").recordId(n.getId())
                .description("Notice picture downloaded: " + n.getTitle()).build());
    }

    public boolean canManage(ParishUserDetails me) {
        return me != null && MANAGERS.contains(me.getRole());
    }

    /**
     * The visibility levels this viewer may see (me is null for a visitor who is not signed in).
     */
    public Set<NoticeVisibility> levelsFor(ParishUserDetails me) {
        if (me == null) {
            return EnumSet.of(NoticeVisibility.PUBLIC);
        }
        if (STAFF.contains(me.getRole())) {
            return EnumSet.allOf(NoticeVisibility.class);
        }
        return me.isVerified()
                ? EnumSet.of(NoticeVisibility.PUBLIC, NoticeVisibility.MEMBERS_ONLY)
                : EnumSet.of(NoticeVisibility.PUBLIC);
    }

    @Transactional(readOnly = true)
    public List<Notice> activeFor(ParishUserDetails me) {
        return notices.findActive(levelsFor(me), LocalDate.now());
    }

    @Transactional(readOnly = true)
    public long countActiveFor(ParishUserDetails me) {
        LocalDate t = LocalDate.now();
        return notices.countByVisibilityInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(levelsFor(me), t, t);
    }

    @Transactional(readOnly = true)
    public List<Notice> all(ParishUserDetails me) {
        requireManage(me);
        return notices.findAllByOrderByStartDateDescIdDesc();
    }

    @Transactional(readOnly = true)
    public Notice get(Integer id, ParishUserDetails me) {
        requireManage(me);
        return notices.findById(id).orElseThrow(() -> new NoSuchElementException("Notice " + id + " not found"));
    }

    /**
     * For the picture download: the notice, but only when this viewer may see it right now (managers always may).
     */
    @Transactional(readOnly = true)
    public Notice viewable(Integer id, ParishUserDetails me) {
        Notice n = notices.findById(id).orElseThrow(() -> new NoSuchElementException("Notice " + id + " not found"));
        if (canManage(me)) {
            return n;
        }
        LocalDate t = LocalDate.now();
        boolean live = !t.isBefore(n.getStartDate()) && !t.isAfter(n.getEndDate());
        if (!live || !levelsFor(me).contains(n.getVisibility())) {
            throw new NoSuchElementException("Notice " + id + " not available");   // 404, not 403: do not reveal it exists
        }
        return n;
    }

    @Transactional
    public Notice create(NoticeForm f, ParishUserDetails me) {
        requireManage(me);
        Notice n = new Notice();
        apply(n, f);
        n.setPostedBy(me.getId());
        attachImage(n, f);
        n = notices.save(n);
        audit.record(AuditEntry.builder().module(AuditModule.NOTICES).action(AuditAction.CREATE)
                .tableName("notices").recordId(n.getId()).newValue(snapshot(n))
                .description("Notice posted: " + n.getTitle() + (n.getImagePath() != null ? " (with picture)" : "")).build());
        return n;
    }

    @Transactional
    public void update(Integer id, NoticeForm f, ParishUserDetails me) {
        requireManage(me);
        Notice n = notices.findById(id).orElseThrow(() -> new NoSuchElementException("Notice " + id + " not found"));
        Map<String, Object> before = snapshot(n);
        String oldImage = n.getImagePath();

        apply(n, f);
        boolean replaced = f.getImage() != null && !f.getImage().isEmpty();
        if (replaced) {
            attachImage(n, f);
        } else if (f.isRemoveImage()) {
            clearImage(n);
        }
        notices.save(n);

        if (oldImage != null && (replaced || f.isRemoveImage())) {
            files.deleteQuietly(oldImage);       // the old picture is no longer referenced
        }
        audit.record(AuditEntry.builder().module(AuditModule.NOTICES).action(AuditAction.UPDATE)
                .tableName("notices").recordId(n.getId()).oldValue(before).newValue(snapshot(n))
                .description("Notice updated: " + n.getTitle()).build());
    }

    @Transactional
    public void delete(Integer id, ParishUserDetails me) {
        requireManage(me);
        Notice n = notices.findById(id).orElseThrow(() -> new NoSuchElementException("Notice " + id + " not found"));
        Map<String, Object> before = snapshot(n);
        notices.delete(n);
        if (n.getImagePath() != null) {
            files.deleteQuietly(n.getImagePath());
        }
        audit.record(AuditEntry.builder().module(AuditModule.NOTICES).action(AuditAction.DELETE)
                .tableName("notices").recordId(id).oldValue(before)
                .description("Notice deleted: " + n.getTitle()).build());
    }

    // ------------------------------------------------------------------

    private void requireManage(ParishUserDetails me) {
        if (!canManage(me)) {
            throw new AccessDeniedException("Not allowed to manage notices");
        }
    }

    private static void apply(Notice n, NoticeForm f) {
        if (f.getEndDate().isBefore(f.getStartDate())) {
            throw new ServiceException("The last day cannot be before the first day.");
        }
        n.setTitle(f.getTitle().trim());
        String body = f.getBody();
        n.setBody(body == null || body.isBlank() ? null : body.trim());
        n.setVisibility(f.getVisibility());
        n.setStartDate(f.getStartDate());
        n.setEndDate(f.getEndDate());
    }

    private void attachImage(Notice n, NoticeForm f) {
        if (f.getImage() == null || f.getImage().isEmpty()) {
            return;
        }
        StoredFile sf = files.store(f.getImage(), StorageCategory.NOTICE_IMAGES);   // checks type, size, content
        n.setImagePath(sf.relativePath());
        n.setImageOriginalName(sf.originalName());
        n.setImageSize(sf.sizeBytes());
    }

    private static void clearImage(Notice n) {
        n.setImagePath(null);
        n.setImageOriginalName(null);
        n.setImageSize(null);
    }

    private static Map<String, Object> snapshot(Notice n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", n.getTitle());
        m.put("body", n.getBody());
        m.put("visibility", n.getVisibility().name());
        m.put("start_date", String.valueOf(n.getStartDate()));
        m.put("end_date", String.valueOf(n.getEndDate()));
        m.put("image", n.getImageOriginalName());
        return m;
    }
}
