package com.parish.parishis.security;

import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.UserStatus;
import com.parish.parishis.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Re-reads the signed-in user on every page request, so that:
 *  - a suspended or deleted account is signed out at its next click, not 30 minutes later;
 *  - verification, role and away changes apply immediately, without signing in again.
 * Not a Spring bean on purpose: SecurityConfig adds it to the security chain only.
 */
public class FreshUserFilter extends OncePerRequestFilter {

    private final UserRepository users;

    public FreshUserFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest r) {
        String p = r.getServletPath();
        return p.startsWith("/css/") || p.startsWith("/js/") || p.startsWith("/img/") || p.startsWith("/fonts/")
                || p.equals("/favicon.svg") || p.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof ParishUserDetails current) {
            Optional<User> row = users.findById(current.getId());
            if (row.isEmpty() || row.get().getStatus() != UserStatus.ACTIVE) {
                SecurityContextHolder.clearContext();
                HttpSession s = req.getSession(false);
                if (s != null) {
                    s.invalidate();
                }
                res.sendRedirect(req.getContextPath() + "/login?error");
                return;
            }
            ParishUserDetails fresh = new ParishUserDetails(row.get());
            if (!fresh.sameAccessAs(current)) {
                var token = UsernamePasswordAuthenticationToken.authenticated(fresh, null, fresh.getAuthorities());
                token.setDetails(auth.getDetails());
                SecurityContextHolder.getContext().setAuthentication(token);
            }
        }
        chain.doFilter(req, res);
    }
}
