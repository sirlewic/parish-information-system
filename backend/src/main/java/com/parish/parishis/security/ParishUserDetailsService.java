package com.parish.parishis.security;

import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.repository.AuditLogRepository;
import com.parish.parishis.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ParishUserDetailsService implements UserDetailsService {

    private final UserRepository users;
    private final AuditLogRepository audit;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return users.findByEmailIgnoreCase(email.trim())
                .map(u -> {
                    long failures = audit.countByUserIdAndActionAndCreatedAtAfterAndDescriptionStartingWith(
                            u.getId(), AuditAction.LOGIN_FAILED,
                            LocalDateTime.now().minus(LoginThrottle.WINDOW), LoginThrottle.FAILED_PREFIX);
                    return (UserDetails) new ParishUserDetails(u, failures < LoginThrottle.MAX_FAILURES);
                })
                .orElseThrow(() -> new UsernameNotFoundException("No account for that email"));
    }
}
