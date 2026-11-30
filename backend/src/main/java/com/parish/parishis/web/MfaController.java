package com.parish.parishis.web;

import com.parish.parishis.security.MfaFilter;
import com.parish.parishis.security.MfaPolicy;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.security.QrSvg;
import com.parish.parishis.service.AccountException;
import com.parish.parishis.service.MfaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** Second step of sign-in (/mfa/verify) and authenticator set-up (/mfa/setup). MfaFilter sends people here. */
@Controller
@RequestMapping("/mfa")
@RequiredArgsConstructor
class MfaController {

    private static final String PENDING_SECRET = "parish.mfa.pending";

    private final MfaService mfa;
    private final MfaPolicy policy;

    // ---- sign-in ----
    @GetMapping("/verify")
    String verifyForm(@AuthenticationPrincipal ParishUserDetails me, HttpSession s) {
        if (!me.isMfaEnabled()) {
            return policy.requiredFor(me.getRole()) ? "redirect:/mfa/setup" : "redirect:/dashboard";
        }
        return passed(s) ? "redirect:/dashboard" : "mfa/verify";
    }

    @PostMapping("/verify")
    String verify(@RequestParam String code, @AuthenticationPrincipal ParishUserDetails me,
                  HttpServletRequest req, Model m) {
        if (!me.isMfaEnabled()) {
            return "redirect:/mfa/setup";
        }
        try {
            mfa.verifyLogin(me.getId(), code);
        } catch (AccountException e) {
            m.addAttribute("error", e.getMessage());
            return "mfa/verify";
        }
        markPassed(req);
        return "redirect:/dashboard";
    }

    // ---- set-up ----
    @GetMapping("/setup")
    String setupForm(@AuthenticationPrincipal ParishUserDetails me, HttpSession s, Model m) {
        if (me.isMfaEnabled()) {
            return "redirect:/profile";
        }
        String secret = (String) s.getAttribute(PENDING_SECRET);
        if (secret == null) {
            secret = mfa.newSecret();
            s.setAttribute(PENDING_SECRET, secret);
        }
        fill(m, me, secret);
        return "mfa/setup";
    }

    @PostMapping("/setup")
    String setup(@RequestParam String code, @AuthenticationPrincipal ParishUserDetails me,
                 HttpServletRequest req, HttpServletResponse res, Model m) {
        HttpSession s = req.getSession();
        String secret = (String) s.getAttribute(PENDING_SECRET);
        if (secret == null) {
            return "redirect:/mfa/setup";
        }
        try {
            List<String> codes = mfa.enrol(me.getId(), secret, code);
            s.removeAttribute(PENDING_SECRET);
            markPassed(req);
            m.addAttribute("codes", codes);
            m.addAttribute("headline", "Two-step verification is on");
            res.setHeader("Cache-Control", "no-store");
            return "mfa/codes";
        } catch (AccountException e) {
            m.addAttribute("error", e.getMessage());
            fill(m, me, secret);
            return "mfa/setup";
        }
    }

    // ---- helpers ----
    private void fill(Model m, ParishUserDetails me, String secret) {
        m.addAttribute("qr", QrSvg.of(mfa.otpauthUri(me.getEmail(), secret)));
        m.addAttribute("secret", secret.replaceAll("(.{4})(?=.)", "$1 "));
        m.addAttribute("required", policy.requiredFor(me.getRole()));
    }

    private static boolean passed(HttpSession s) {
        return s != null && Boolean.TRUE.equals(s.getAttribute(MfaFilter.SESSION_OK));
    }

    /** New session id on the privilege change (session-fixation protection), then mark the session done. */
    static void markPassed(HttpServletRequest req) {
        req.getSession();
        req.changeSessionId();
        req.getSession().setAttribute(MfaFilter.SESSION_OK, Boolean.TRUE);
    }
}
