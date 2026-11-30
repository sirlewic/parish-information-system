package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.AuditLog;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Append and read only.
 */
public interface AuditLogRepository extends Repository<AuditLog, Integer> {

    AuditLog save(AuditLog entry);

    /**
     * Everything (Vicar).
     */
    Page<AuditLog> findAll(Pageable pageable);

    /**
     * Entries in the role's modules, plus anything the user did or that was done to them.
     */
    @Query("""
            select a from AuditLog a
            where a.module in :modules or a.userId = :uid or a.affectedUserId = :uid
            """)
    Page<AuditLog> findVisible(@Param("modules") Collection<AuditModule> modules,
                               @Param("uid") Integer uid, Pageable pageable);

    /**
     * Only the user's own history (roles with no module scope).
     */
    @Query("select a from AuditLog a where a.userId = :uid or a.affectedUserId = :uid")
    Page<AuditLog> findOwn(@Param("uid") Integer uid, Pageable pageable);

    /**
     * Accounts with at least :max failed sign-ins since :since (i.e. currently locked out). Used by the System page.
     */
    @Query("""
            select a.userId from AuditLog a
            where a.action = :action and a.description like 'Failed sign-in%' and a.userId is not null and a.createdAt > :since
            group by a.userId having count(a) >= :max
            """)
    List<Integer> lockedUserIds(@Param("action") AuditAction action,
                                          @Param("since") LocalDateTime since, @Param("max") long max);

    /**
     * Used by the sign-in throttle: recent failed attempts against one account.
     */
    long countByUserIdAndActionAndCreatedAtAfterAndDescriptionStartingWith(
            Integer userId, AuditAction action, LocalDateTime since, String descriptionPrefix);
}
