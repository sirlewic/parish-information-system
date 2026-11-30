package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.Sermon;
import com.parish.parishis.domain.entity.SermonSuggestion;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.SuggestionStatus;
import com.parish.parishis.repository.SermonRepository;
import com.parish.parishis.repository.SermonSuggestionRepository;
import com.parish.parishis.repository.UserRepository;
import com.parish.parishis.security.ParishUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Congregant suggestions on sermon notes.
 *
 *  - Only a signed-in, Secretary-verified member may suggest, and only on the most recent published sermon.
 *  - A person may have at most MAX_PENDING suggestions waiting for review on one sermon.
 *  - Approved suggestions are public (first name and last initial only); the Vicar reviews, or the Curate while the Vicar is away.
 */
@Service
@RequiredArgsConstructor
public class SuggestionService {

    static final int MAX_PENDING = 3;
    static final int MIN_LEN = 5;
    static final int MAX_LEN = 1000;

    /** One approved comment as the public sees it. */
    public record Comment(String author, String text, LocalDateTime when) {}

    /** state: OPEN (form shown), SIGN_IN, NOT_VERIFIED, CLOSED (not the latest sermon). */
    public record Panel(String state, List<Comment> approved, List<String> minePending) {}

    /** One row on the review screen. */
    public record PendingView(Integer id, String author, String sermonTitle, String sermonDate, String text,
                              LocalDateTime submittedAt, boolean latest) {}

    private final SermonSuggestionRepository suggestions;
    private final SermonRepository sermons;
    private final UserRepository users;
    private final ServicePermissions permissions;
    private final AuditService audit;

    @Transactional(readOnly = true)
    public Optional<Sermon> latestSermon() {
        return sermons.findLatestPublished(PageRequest.of(0, 1)).stream().findFirst();
    }

    @Transactional(readOnly = true)
    public Panel panel(Sermon sermon, ParishUserDetails me) {
        List<SermonSuggestion> approved = suggestions
                .findBySermonIdAndStatusOrderBySubmittedAtDesc(sermon.getId(), SuggestionStatus.APPROVED);
        Map<Integer, String> names = publicNames(approved.stream().map(SermonSuggestion::getUserId).collect(Collectors.toSet()));
        List<Comment> comments = approved.stream()
                .map(s -> new Comment(names.getOrDefault(s.getUserId(), "A member"), s.getSuggestionText(), s.getSubmittedAt()))
                .toList();

        boolean latest = latestSermon().map(l -> l.getId().equals(sermon.getId())).orElse(false);
        String state;
        List<String> mine = List.of();
        if (!latest) {
            state = "CLOSED";
        } else if (me == null) {
            state = "SIGN_IN";
        } else if (!me.isVerified()) {
            state = "NOT_VERIFIED";
        } else {
            state = "OPEN";
        }
        if (me != null) {
            mine = suggestions.findBySermonIdAndUserIdAndStatusOrderBySubmittedAtDesc(sermon.getId(), me.getId(), SuggestionStatus.PENDING)
                    .stream().map(SermonSuggestion::getSuggestionText).toList();
        }
        return new Panel(state, comments, mine);
    }

    @Transactional
    public void submit(Integer sermonId, String text, ParishUserDetails me) {
        if (me == null || !me.isVerified()) {
            throw new AccessDeniedException("Only verified members can suggest");
        }
        String t = text == null ? "" : text.trim();
        if (t.length() < MIN_LEN) {
            throw new ServiceException("Write a little more so the Vicar can understand the suggestion.");
        }
        if (t.length() > MAX_LEN) {
            throw new ServiceException("Keep the suggestion under " + MAX_LEN + " characters.");
        }
        Sermon sermon = sermons.findById(sermonId).orElseThrow(() -> new NoSuchElementException("Sermon not found"));
        boolean latest = latestSermon().map(l -> l.getId().equals(sermonId)).orElse(false);
        if (!latest) {
            throw new ServiceException("Suggestions are open for the most recent sermon only.");
        }
        if (suggestions.countBySermonIdAndUserIdAndStatus(sermonId, me.getId(), SuggestionStatus.PENDING) >= MAX_PENDING) {
            throw new ServiceException("You already have " + MAX_PENDING + " suggestions waiting for review. Please wait for the Vicar.");
        }
        SermonSuggestion s = new SermonSuggestion();
        s.setSermon(sermon);
        s.setUserId(me.getId());
        s.setSuggestionText(t);
        s = suggestions.save(s);
        audit.record(AuditEntry.builder().module(AuditModule.SERMONS).action(AuditAction.CREATE)
                .tableName("sermon_suggestions").recordId(s.getId())
                .newValue(Map.of("sermon", sermon.getSermonTitle(), "status", "PENDING"))
                .description("Sermon suggestion submitted for: " + sermon.getSermonTitle()).build());
    }

    @Transactional(readOnly = true)
    public long pendingCount() {
        return suggestions.countByStatus(SuggestionStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public List<PendingView> pending(ParishUserDetails me) {
        requireReview(me);
        List<SermonSuggestion> rows = suggestions.findByStatusOrderBySubmittedAtAsc(SuggestionStatus.PENDING);
        Map<Integer, User> authors = users.findAllById(rows.stream().map(SermonSuggestion::getUserId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(User::getId, u -> u));
        Integer latestId = latestSermon().map(Sermon::getId).orElse(null);
        return rows.stream().map(s -> {
            User u = authors.get(s.getUserId());
            Sermon v = s.getSermon();
            return new PendingView(s.getId(), u == null ? "Unknown" : u.getFullName(), v.getSermonTitle(),
                    String.valueOf(v.getService().getServiceDate()), s.getSuggestionText(), s.getSubmittedAt(),
                    v.getId().equals(latestId));
        }).toList();
    }

    @Transactional
    public void review(Integer id, boolean approve, ParishUserDetails me) {
        requireReview(me);
        SermonSuggestion s = suggestions.findById(id).orElseThrow(() -> new NoSuchElementException("Suggestion not found"));
        if (s.getStatus() != SuggestionStatus.PENDING) {
            throw new ServiceException("That suggestion has already been reviewed.");
        }
        s.setStatus(approve ? SuggestionStatus.APPROVED : SuggestionStatus.REJECTED);
        s.setReviewedBy(me.getId());
        s.setReviewedAt(LocalDateTime.now());
        suggestions.save(s);
        audit.record(AuditEntry.builder().module(AuditModule.SERMONS)
                .action(approve ? AuditAction.APPROVE : AuditAction.REJECT)
                .tableName("sermon_suggestions").recordId(s.getId()).affectedUserId(s.getUserId())
                .oldValue(Map.of("status", "PENDING")).newValue(Map.of("status", s.getStatus().name()))
                .description((approve ? "Sermon suggestion approved" : "Sermon suggestion rejected")).build());
    }

    private void requireReview(ParishUserDetails me) {
        if (me == null || !permissions.canReviewSuggestions(me)) {
            throw new AccessDeniedException("Not allowed to review suggestions");
        }
    }

    /** "Grace M." style names, so the public page never shows a full name or an email. */
    private Map<Integer, String> publicNames(Set<Integer> ids) {
        Map<Integer, String> out = new HashMap<>();
        for (User u : users.findAllById(ids)) {
            String[] parts = u.getFullName().trim().split("\\s+");
            String name = parts[0];
            if (parts.length > 1) {
                name += " " + Character.toUpperCase(parts[parts.length - 1].charAt(0)) + ".";
            }
            out.put(u.getId(), name);
        }
        return out;
    }
}
