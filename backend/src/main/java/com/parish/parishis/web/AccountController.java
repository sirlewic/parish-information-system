package com.parish.parishis.web;

import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.domain.enums.UserStatus;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.AccountException;
import com.parish.parishis.service.AccountService;
import com.parish.parishis.service.MfaService;
import com.parish.parishis.web.form.StaffForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Parish admin screens. /accounts/** is restricted to the Secretary in SecurityConfig. */
@Controller
@RequestMapping("/accounts")
@RequiredArgsConstructor
class AccountController {

    private final AccountService accounts;
    private final MfaService mfa;

    @GetMapping
    String list(@RequestParam(required = false) String q, Model m) {
        m.addAttribute("users", accounts.search(q));
        m.addAttribute("q", q == null ? "" : q);
        return "accounts/list";
    }

    @GetMapping("/new")
    String newForm(Model m) {
        m.addAttribute("form", new StaffForm());
        m.addAttribute("roles", Role.values());
        return "accounts/new";
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") StaffForm form, BindingResult br, Model m,
                  @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        m.addAttribute("roles", Role.values());
        if (br.hasErrors()) {
            return "accounts/new";
        }
        try {
            boolean emailed = accounts.createStaff(form.getFullName(), form.getEmail(), form.getPhone(), form.getRole(), me);
            ra.addFlashAttribute(emailed ? "ok" : "warn", emailed
                    ? "Account created. A setup link was emailed to " + form.getEmail() + "."
                    : "Account created, but the email could not be sent. Use \"Resend link\" once email is working.");
        } catch (AccountException e) {
            br.reject("account", e.getMessage());
            return "accounts/new";
        }
        return "redirect:/accounts";
    }

    @PostMapping("/{id}/verified")
    String verified(@PathVariable Integer id, @RequestParam boolean value, RedirectAttributes ra) {
        return run(ra, () -> accounts.setVerified(id, value), value ? "Member verified." : "Verification removed.");
    }

    @PostMapping("/{id}/status")
    String status(@PathVariable Integer id, @RequestParam UserStatus value,
                  @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return run(ra, () -> accounts.setStatus(id, value, me),
                value == UserStatus.SUSPENDED ? "Account suspended." : "Account reactivated.");
    }

    @PostMapping("/{id}/away")
    String away(@PathVariable Integer id, @RequestParam boolean value,
                @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return run(ra, () -> accounts.setAway(id, value, me), value ? "Marked away." : "Marked back.");
    }

    @PostMapping("/{id}/invite")
    String invite(@PathVariable Integer id, RedirectAttributes ra) {
        try {
            boolean sent = accounts.resendInvite(id);
            ra.addFlashAttribute(sent ? "ok" : "warn",
                    sent ? "Setup link sent." : "The email could not be sent. Check the mail settings.");
        } catch (AccountException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/accounts";
    }

    @PostMapping("/{id}/mfa-reset")
    String mfaReset(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return run(ra, () -> mfa.resetFor(id, me),
                "Two-step verification reset. They will set it up again at their next sign-in.");
    }

    private String run(RedirectAttributes ra, Runnable action, String okMessage) {
        try {
            action.run();
            ra.addFlashAttribute("ok", okMessage);
        } catch (AccountException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/accounts";
    }
}
