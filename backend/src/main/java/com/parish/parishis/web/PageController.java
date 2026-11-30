package com.parish.parishis.web;

import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.NoticeService;
import com.parish.parishis.service.ServiceBrowseService;
import com.parish.parishis.service.SuggestionService;
import com.parish.parishis.web.form.RegisterForm;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
class PageController {

    private final ServiceBrowseService browse;
    private final NoticeService notices;
    private final SuggestionService suggestions;

    @GetMapping("/")
    String home(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("notices", notices.activeFor(me));
        suggestions.latestSermon().ifPresent(v -> {
            m.addAttribute("sermon", v);
            m.addAttribute("svc", v.getService());
            m.addAttribute("readings", browse.readings(v.getService().getId()));
            m.addAttribute("panel", suggestions.panel(v, me));
            m.addAttribute("back", "/");
        });
        m.addAttribute("upcoming", browse.upcoming());
        return "home";
    }

    @GetMapping("/login")
    String login(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        if (me != null) {
            return "redirect:/dashboard";
        }
        m.addAttribute("mode", "signin");
        m.addAttribute("form", new RegisterForm());
        return "auth/login";
    }
}
