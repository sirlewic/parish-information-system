package com.parish.parishis.service;

import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.domain.enums.UserStatus;
import com.parish.parishis.repository.UserRepository;
import com.parish.parishis.security.ParishUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * The rules for service orders, in one place:
 * <p>
 * - Defining (create, edit, readings, templates): the Vicar, the Curate and the Secretary, at any time.
 * - Publishing keeps the hierarchy: the Vicar; the Curate when no active Vicar is in office;
 * the Secretary when neither a Vicar nor a Curate is available. "Away" is read from users.is_away on every call.
 * - Songs: the Praise team, plus everyone who may define.
 * - Sermon notes: the Secretary, Vicar and Curate.
 * - Run sheet: Vicar, Curate, Secretary, Praise team, Media team.
 */
@Component
@RequiredArgsConstructor
public class ServicePermissions {

    private final UserRepository users;

    /**
     * Days after the service date during which it can still be edited (sermon review period).
     */
    public static final int EDIT_DAYS = 7;

    /**
     * True once the editing period is over and the Vicar has not reopened it. Applies to everyone.
     */
    public boolean isLocked(Service s) {
        if (s.getReopenedUntil() != null && LocalDateTime.now().isBefore(s.getReopenedUntil())) {
            return false;
        }
        return LocalDate.now().isAfter(s.getServiceDate().plusDays(EDIT_DAYS));
    }

    public boolean canDefine(ParishUserDetails me) {
        return switch (me.getRole()) {
            case VICAR, CURATE, SECRETARY -> true;
            default -> false;
        };
    }

    public boolean canPublish(ParishUserDetails me) {
        return switch (me.getRole()) {
            case VICAR -> true;
            case CURATE -> !someoneAvailable(Role.VICAR);
            case SECRETARY -> !someoneAvailable(Role.VICAR) && !someoneAvailable(Role.CURATE);
            default -> false;
        };
    }

    public boolean canEnterSongs(ParishUserDetails me) {
        return me.getRole() == Role.PRAISE_TEAM || canDefine(me);
    }

    public boolean canEditSermon(ParishUserDetails me) {
        return canDefine(me);
    }

    public boolean canViewRunSheet(ParishUserDetails me) {
        return switch (me.getRole()) {
            case VICAR, CURATE, SECRETARY, PRAISE_TEAM, MEDIA_TEAM -> true;
            default -> false;
        };
    }

    /**
     * Approving or rejecting congregant sermon suggestions: the Vicar; the Curate while no Vicar is in office.
     */
    public boolean canReviewSuggestions(ParishUserDetails me) {
        return switch (me.getRole()) {
            case VICAR -> true;
            case CURATE -> !someoneAvailable(Role.VICAR);
            default -> false;
        };
    }

    /**
     * True if at least one active person in this role is in office.
     */
    private boolean someoneAvailable(Role role) {
        List<User> active = users.findByRoleAndStatus(role, UserStatus.ACTIVE);
        return active.stream().anyMatch(u -> !u.isAway());
    }
}
