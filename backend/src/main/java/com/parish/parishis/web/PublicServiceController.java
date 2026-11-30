package com.parish.parishis.web;

import com.parish.parishis.domain.entity.Sermon;
import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.ServiceBrowseService;
import com.parish.parishis.service.SuggestionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Public, no sign-in: the list of published services and each service's page. Drafts are never shown here. */
@Controller
@RequestMapping("/services")
@RequiredArgsConstructor
class PublicServiceController {

    private final ServiceBrowseService browse;
    private final SuggestionService suggestions;

    @GetMapping
    String list(@RequestParam(defaultValue = "") String q,
                @RequestParam(defaultValue = "") String type,
                @RequestParam(defaultValue = "0") int year,
                @RequestParam(defaultValue = "0") int page,
                Model m) {
        String term = ServiceBrowseService.cleanSearch(q);
        m.addAttribute("page", browse.search(term, type, year, page));
        m.addAttribute("types", browse.publishedTypes());
        m.addAttribute("years", browse.publishedYears());
        m.addAttribute("q", term);
        m.addAttribute("type", type);
        m.addAttribute("year", year);
        return "services/list";
    }

    @GetMapping("/{id:\\d+}")
    String detail(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        Service s = browse.published(id);
        m.addAttribute("svc", s);
        m.addAttribute("readings", browse.readings(id));
        m.addAttribute("songs", browse.songs(id));
        Sermon v = browse.sermonOf(id).orElse(null);
        m.addAttribute("sermon", v);
        if (v != null) {
            m.addAttribute("panel", suggestions.panel(v, me));
            m.addAttribute("back", "/services/" + id);
        }
        return "services/detail";
    }
}
