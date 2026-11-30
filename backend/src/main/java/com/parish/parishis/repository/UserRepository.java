package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import com.parish.parishis.domain.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findByRoleAndStatus(Role role, UserStatus status);

    long countByRoleAndStatus(Role role, UserStatus status);

    List<User> findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCaseOrderByFullName(String name, String email);

    List<User> findAllByOrderByFullName();

    long countByRoleAndVerified(Role role, boolean verified);
}
