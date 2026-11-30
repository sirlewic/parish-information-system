package com.parish.parishis.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Password sign-in alone does not finish a session for people who use two-step verification.
 * Until the session is marked done, every page except /mfa/**, /logout and static files redirects to the right step:
 *   - role requires it and it is not set up yet  -> /mfa/setup
 *   - it is set up and this session has not passed it -> /mfa/verify
 * The mark lives in the server-side session (never in a cookie the browser could edit) and a new session after
 * sign-in starts without it. Not a Spring bean: SecurityConfig adds it to the security chain.
 */
public class MfaFilter extends OncePerRequestFilter {

    /** Session attribute set by MfaController once the code has been accepted. */
    public static final String SESSION_OK = "parish.mfa.ok";

    private final MfaPolicy policy;

    public MfaFilter(MfaPolicy policy) {
        this.policy = policy;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest r) {
        String p = r.getServletPath();
        return p.startsWith("/css/") || p.startsWith("/js/") || p.startsWith("/img/") || p.startsWith("/fonts/")
                || p.startsWith("/mfa/") || p.equals("/logout") || p.equals("/error") || p.equals("/favicon.ico")
                || p.equals("/favicon.svg");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof ParishUserDetails me) {
            // Checked first so a reset by the Secretary takes effect at the person's very next click.
            if (policy.requiredFor(me.getRole()) && !me.isMfaEnabled()) {
                res.sendRedirect(req.getContextPath() + "/mfa/setup");
                return;
            }
            HttpSession s = req.getSession(false);
            boolean passed = s != null && Boolean.TRUE.equals(s.getAttribute(SESSION_OK));
            if (me.isMfaEnabled() && !passed) {
                res.sendRedirect(req.getContextPath() + "/mfa/verify");
                return;
            }
        }
        chain.doFilter(req, res);
    }
}
