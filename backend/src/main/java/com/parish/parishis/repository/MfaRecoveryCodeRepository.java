package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.MfaRecoveryCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MfaRecoveryCodeRepository extends JpaRepository<MfaRecoveryCode, Integer> {

    Optional<MfaRecoveryCode> findByUserIdAndCodeHashAndUsedAtIsNull(Integer userId, String codeHash);

    long countByUserIdAndUsedAtIsNull(Integer userId);

    void deleteByUserId(Integer userId);
}
