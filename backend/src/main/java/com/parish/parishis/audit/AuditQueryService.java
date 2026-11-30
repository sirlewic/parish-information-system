package com.parish.parishis.audit;

import com.parish.parishis.domain.entity.AuditLog;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.repository.AuditLogRepository;
import com.parish.parishis.repository.AuditRoleScopeRepository;
import com.parish.parishis.repository.UserRepository;
import com.parish.parishis.security.ParishUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Who sees what:
 *  - Vicar: everything.
 *  - Other roles: entries in the modules listed for their role in audit_role_scope,
 *    plus entries about their own account.
 *  - IT Admin: same scope rule, but record content (old/new values) is withheld.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuditQueryService {

    private final AuditLogRepository logs;
    private final AuditRoleScopeRepository scopes;
    private final UserRepository users;

    public Page<AuditView> visibleTo(ParishUserDetails me, int page, int size) {
        Pageable p = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));

        Page<AuditLog> rows;
        if (me.getRole() == Role.VICAR) {
            rows = logs.findAll(p);
        } else {
            Set<AuditModule> modules = new HashSet<>();
            scopes.findByRole(me.getRole()).forEach(s -> modules.add(s.getModule()));
            rows = modules.isEmpty()
                    ? logs.findOwn(me.getId(), p)
                    : logs.findVisible(modules, me.getId(), p);
        }

        Set<Integer> ids = new HashSet<>();
        rows.forEach(a -> {
            if (a.getUserId() != null) ids.add(a.getUserId());
            if (a.getAffectedUserId() != null) ids.add(a.getAffectedUserId());
        });
        Map<Integer, String> names = users.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));

        boolean withholdContent = me.getRole() == Role.IT_ADMIN;
        return rows.map(a -> new AuditView(
                a.getId(), a.getCreatedAt(),
                names.get(a.getUserId()), names.get(a.getAffectedUserId()),
                a.getModule(), a.getAction(), a.getTableName(), a.getRecordId(), a.getDescription(),
                withholdContent ? null : a.getOldValue(),
                withholdContent ? null : a.getNewValue(),
                a.getIpAddress()));
    }
}
