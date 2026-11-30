package com.parish.parishis.web;

import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.ServiceException;
import com.parish.parishis.service.SuggestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Members send suggestions; the Vicar (or the Curate while the Vicar is away) approves or rejects them. */
@Controller
@RequiredArgsConstructor
class SuggestionController {

    private final SuggestionService suggestions;

    /** Sent from the sermon block on the home page and on a service page. */
    @PostMapping("/sermons/{sermonId:\\d+}/suggestions")
    String submit(@PathVariable Integer sermonId, @RequestParam String text,
                  @RequestParam(defaultValue = "/") String back,
                  @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            suggestions.submit(sermonId, text, me);
            ra.addFlashAttribute("ok", "Thank you. Your suggestion is waiting for the Vicar to review.");
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
            ra.addFlashAttribute("draft", text);
        }
        return "redirect:" + safe(back) + "#suggestions";
    }

    @GetMapping("/manage/suggestions")
    String review(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("items", suggestions.pending(me));
        return "manage/suggestions";
    }

    @PostMapping("/manage/suggestions/{id:\\d+}/approve")
    String approve(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return decide(id, true, me, ra);
    }

    @PostMapping("/manage/suggestions/{id:\\d+}/reject")
    String reject(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return decide(id, false, me, ra);
    }

    private String decide(Integer id, boolean approve, ParishUserDetails me, RedirectAttributes ra) {
        try {
            suggestions.review(id, approve, me);
            ra.addFlashAttribute("ok", approve ? "Approved. It now shows under the sermon." : "Rejected.");
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/manage/suggestions";
    }

    /** Only our own pages: "/" or "/services/123". Anything else (another site, odd characters) goes to the home page. */
    private static String safe(String back) {
        return back != null && (back.equals("/") || back.matches("/services/\\d+")) ? back : "/";
    }
}
