package com.parish.parishis.web;

import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.DashboardService;
import com.parish.parishis.service.NoticeService;
import com.parish.parishis.service.ServiceBrowseService;
import com.parish.parishis.service.ServicePermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.LocalTime;

/** The signed-in home screen. The numbers on it are worked out in DashboardService. */
@Controller
@RequiredArgsConstructor
public class DashboardController {

    private final ServiceBrowseService browse;
    private final DashboardService figures;
    private final NoticeService notices;
    private final ServicePermissions permissions;

    @GetMapping("/dashboard")
    String dashboard(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        int hour = LocalTime.now().getHour();
        m.addAttribute("greeting", hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening");
        m.addAttribute("today", LocalDate.now());
        m.addAttribute("canManageNotices", notices.canManage(me));
        m.addAttribute("canDefine", permissions.canDefine(me));
        m.addAttribute("canReview", permissions.canReviewSuggestions(me));
        return "dashboard/index";
    }

    // ---- lazy-loaded blocks: each returns one Thymeleaf fragment, not a full page ----

    @GetMapping("/dashboard/stats")
    String statsBlock(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("stats", figures.stats(me));
        return "dashboard/fragments :: stats";
    }

    @GetMapping("/dashboard/upcoming")
    String upcomingBlock(Model m) {
        m.addAttribute("upcoming", browse.upcoming());
        return "dashboard/fragments :: upcoming";
    }

    @GetMapping("/dashboard/notices")
    String noticesBlock(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("notices", notices.activeFor(me));
        return "dashboard/fragments :: notices";
    }
}
