package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Integer> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    long countByUserIdAndCreatedAtAfter(Integer userId, LocalDateTime since);

    /** Called when a password is set: every other outstanding link for that user stops working. */
    @Modifying
    @Query("update PasswordResetToken t set t.usedAt = :now where t.userId = :uid and t.usedAt is null")
    int invalidateAllFor(@Param("uid") Integer userId, @Param("now") LocalDateTime now);
}
