package com.parish.parishis.web;

import com.parish.parishis.service.AccountException;
import com.parish.parishis.service.AccountService;
import com.parish.parishis.service.PasswordPolicy;
import com.parish.parishis.service.PasswordResetService;
import com.parish.parishis.web.form.ForgotForm;
import com.parish.parishis.web.form.PasswordForm;
import com.parish.parishis.web.form.RegisterForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Public pages: sign-up, forgot password, and the emailed-link page. */
@Controller
@RequiredArgsConstructor
class AuthController {

    private final AccountService accounts;
    private final PasswordResetService resets;

    // ---- register ----
    @GetMapping("/register")
    String registerForm(Model m) {
        m.addAttribute("form", new RegisterForm());
        m.addAttribute("mode", "signup");
        return "auth/login";          // same card as sign-in, opened on the sign-up side
    }

    @PostMapping("/register")
    String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult br, Model m) {
        m.addAttribute("mode", "signup");
        if (!br.hasFieldErrors("password") && !br.hasFieldErrors("confirm")
                && !form.getPassword().equals(form.getConfirm())) {
            br.rejectValue("confirm", "mismatch", "The passwords do not match.");
        }
        if (!br.hasFieldErrors("password") && !br.hasFieldErrors("fullName") && !br.hasFieldErrors("email")) {
            // one message per broken rule, all shown under the password box
            for (String problem : PasswordPolicy.problems(form.getPassword(), form.getFullName(), form.getEmail())) {
                br.rejectValue("password", "weak", problem);
            }
        }
        if (br.hasErrors()) {
            return "auth/login";
        }
        try {
            accounts.register(form.getFullName(), form.getEmail(), form.getPhone(), form.getPassword());
        } catch (AccountException e) {
            br.reject("account", e.getMessage());
            return "auth/login";
        }
        return "redirect:/login?registered";
    }

    // ---- forgot password ----
    @GetMapping("/forgot-password")
    String forgotForm(Model m) {
        m.addAttribute("form", new ForgotForm());
        return "auth/forgot";
    }

    @PostMapping("/forgot-password")
    String forgot(@Valid @ModelAttribute("form") ForgotForm form, BindingResult br) {
        if (br.hasErrors()) {
            return "auth/forgot";
        }
        resets.requestReset(form.getEmail());
        return "redirect:/forgot-password?sent";     // same answer whether or not the email has an account
    }

    // ---- emailed link ----
    @GetMapping("/reset-password")
    String resetForm(@RequestParam(required = false) String token, Model m) {
        boolean valid = resets.validate(token).isPresent();
        m.addAttribute("valid", valid);
        PasswordForm f = new PasswordForm();
        f.setToken(valid ? token : null);
        m.addAttribute("form", f);
        return "auth/reset";
    }

    @PostMapping("/reset-password")
    String reset(@Valid @ModelAttribute("form") PasswordForm form, BindingResult br, Model m) {
        m.addAttribute("valid", true);
        if (!br.hasFieldErrors("password") && !br.hasFieldErrors("confirm")
                && !form.getPassword().equals(form.getConfirm())) {
            br.rejectValue("confirm", "mismatch", "The passwords do not match.");
        }
        if (br.hasErrors()) {
            return "auth/reset";
        }
        try {
            resets.complete(form.getToken(), form.getPassword());
        } catch (AccountException e) {
            br.reject("account", e.getMessage());
            return "auth/reset";
        }
        return "redirect:/login?reset";
    }
}
