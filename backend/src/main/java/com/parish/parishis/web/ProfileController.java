package com.parish.parishis.web;

import com.parish.parishis.security.MfaPolicy;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.AccountException;
import com.parish.parishis.service.AccountService;
import com.parish.parishis.service.MfaService;
import com.parish.parishis.web.form.PasswordForm;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/profile")
@RequiredArgsConstructor
class ProfileController {

    private final AccountService accounts;
    private final MfaService mfa;
    private final MfaPolicy mfaPolicy;

    @GetMapping
    String view(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("form", new PasswordForm());
        return profile(me, m);
    }

    @PostMapping("/mfa/disable")
    String mfaDisable(@RequestParam String password, @RequestParam String code,
                      @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            mfa.disable(me, password, code);
            ra.addFlashAttribute("ok", "Two-step verification is off.");
        } catch (AccountException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/profile";
    }

    @PostMapping("/mfa/codes")
    String mfaCodes(@RequestParam String code, @AuthenticationPrincipal ParishUserDetails me,
                    HttpServletResponse res, Model m, RedirectAttributes ra) {
        try {
            m.addAttribute("codes", mfa.regenerateRecoveryCodes(me, code));
            m.addAttribute("headline", "New recovery codes");
            res.setHeader("Cache-Control", "no-store");
            return "mfa/codes";
        } catch (AccountException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/profile";
        }
    }

    @PostMapping("/password")
    String changePassword(@Valid @ModelAttribute("form") PasswordForm form, BindingResult br,
                          @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasFieldErrors("password") && !br.hasFieldErrors("confirm")
                && !form.getPassword().equals(form.getConfirm())) {
            br.rejectValue("confirm", "mismatch", "The passwords do not match.");
        }
        if (br.hasErrors()) {
            return profile(me, m);
        }
        try {
            accounts.changePassword(me, form.getCurrent(), form.getPassword());
        } catch (AccountException e) {
            br.reject("account", e.getMessage());
            return profile(me, m);
        }
        ra.addFlashAttribute("ok", "Password changed.");
        return "redirect:/profile";
    }

    @PostMapping("/away")
    String away(@RequestParam boolean value, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            accounts.setAway(me.getId(), value, me);
            ra.addFlashAttribute("ok", value ? "You are marked away." : "Welcome back.");
        } catch (AccountException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/profile";
    }

    /** What the profile page needs besides the form. Every path that shows the page, including a failed password change, goes through here. */
    private String profile(ParishUserDetails me, Model m) {
        m.addAttribute("mfaRequired", mfaPolicy.listedFor(me.getRole()));
        m.addAttribute("codesLeft", me.isMfaEnabled() ? mfa.recoveryCodesLeft(me.getId()) : 0);
        return "profile";
    }
}
