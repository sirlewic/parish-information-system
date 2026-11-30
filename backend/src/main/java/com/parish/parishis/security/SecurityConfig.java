package com.parish.parishis.security;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.repository.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.security.web.context.SecurityContextHolderFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Plain BCrypt: every users.password_hash must be a $2a$/$2b$ hash with no {bcrypt} prefix.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, LogoutSuccessHandler logoutHandler, UserRepository users, MfaPolicy mfaPolicy) throws Exception {
        http.addFilterBefore(new RateLimitFilter(), SecurityContextHolderFilter.class)
                .addFilterAfter(new FreshUserFilter(users), SecurityContextHolderFilter.class)
                // Runs after FreshUserFilter so it sees the current mfa_enabled value. Blocks every page except /mfa/** until the second step is done.
                .addFilterAfter(new MfaFilter(mfaPolicy), FreshUserFilter.class)
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/css/**", "/js/**", "/img/**", "/fonts/**", "/favicon.ico", "/favicon.svg", "/error").permitAll()
                        // Actuator health check
                        .requestMatchers("/actuator/health/**").permitAll()
                        // Public pages (landing, service list, sermon archive) are added here as those modules are built.
                        .requestMatchers("/", "/login", "/register", "/forgot-password", "/reset-password").permitAll()
                        // Public service list and each published service's page (drafts are filtered out in the controller).
                        .requestMatchers(HttpMethod.GET, "/services", "/services/*", "/sermons", "/notices", "/files/notices/*").permitAll()
                        // Service order screens. Who may change what is decided by ServicePermissions.
                        .requestMatchers("/manage/services/**").hasAnyRole(Role.VICAR.name(), Role.CURATE.name(), Role.SECRETARY.name(), Role.PRAISE_TEAM.name(), Role.MEDIA_TEAM.name())
                        // Notices: Vicar, Curate, Secretary. Suggestion review: Vicar, Curate (the Curate only while the Vicar is away; checked in the service).
                        .requestMatchers("/manage/notices/**").hasAnyRole(Role.VICAR.name(), Role.CURATE.name(), Role.SECRETARY.name())
                        .requestMatchers("/manage/suggestions/**").hasAnyRole(Role.VICAR.name(), Role.CURATE.name())
                        // Finance: viewing for Secretary, Vicar, Curate; changes are Secretary-only (checked in FinanceService).
                        .requestMatchers("/finance/**").hasAnyRole(Role.VICAR.name(), Role.CURATE.name(), Role.SECRETARY.name())
                        // Sacramental records and certificates: Secretary, Vicar, Curate may open them; who may change what is in CertificatePermissions.
                        .requestMatchers("/records/**", "/certificates/**").hasAnyRole(Role.VICAR.name(), Role.CURATE.name(), Role.SECRETARY.name())
                        // Second step of sign-in and set-up: any signed-in user (MfaFilter keeps everyone else out of the rest until it is done).
                        .requestMatchers("/mfa/**").authenticated()
                        // Personal notes: any signed-in user; each note is reachable only by its owner (checked in PersonalNoteService).
                        .requestMatchers("/notes/**").authenticated()
                        // IT Admin only: read-only System page (no parish content).
                        .requestMatchers("/system/**").hasRole(Role.IT_ADMIN.name())
                        // Parish admin only.
                        .requestMatchers("/accounts/**").hasRole(Role.SECRETARY.name())
                        // Everything else needs a signed-in user; each module adds its own rules as it is built.
                        .anyRequest().authenticated()
                )
                // Only this site may frame its own pages (clickjacking). The certificate preview page holds its PDF in a same-site frame;
                // 'none' made the browser's PDF viewer fail with "Failed to load PDF document".
                .headers(h -> h.contentSecurityPolicy(c -> c.policyDirectives("frame-ancestors 'self'"))
                        .frameOptions(f -> f.sameOrigin()))
                .formLogin(f -> f
                        .loginPage("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/dashboard", true)
                        .failureUrl("/login?error")
                        .permitAll()
                )
                .logout(l -> l
                        .logoutUrl("/logout")          // POST only, CSRF-protected
                        .logoutSuccessHandler(logoutHandler)
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                );

        return http.build();
    }

    @Bean
    LogoutSuccessHandler logoutSuccessHandler(AuditService audit) {
        return (request, response, authentication) -> {
            if (authentication != null && authentication.getPrincipal() instanceof ParishUserDetails p) {
                audit.recordIndependent(AuditEntry.builder()
                        .module(AuditModule.SECURITY)
                        .action(AuditAction.LOGOUT)
                        .tableName("users")
                        .recordId(p.getId())
                        .actorUserId(p.getId())
                        .description("Signed out")
                        .build());
            }
            response.sendRedirect(request.getContextPath() + "/login?logout");
        };
    }
}
