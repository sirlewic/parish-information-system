package com.parish.parishis.web;

import com.parish.parishis.service.CalendarService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;

/** Public calendars: services at /services/calendar, sermon archive at /sermons. */
@Controller
@RequiredArgsConstructor
class CalendarController {

    private final CalendarService calendar;

    @GetMapping("/services/calendar")
    String services(@RequestParam(required = false) String ym, @RequestParam(required = false) String day, Model m) {
        m.addAttribute("mv", calendar.services(month(ym), day(day)));
        m.addAttribute("base", "/services/calendar");
        m.addAttribute("heading", "Service calendar");
        m.addAttribute("intro", "Days with a service are marked. Choose a day to see its services.");
        m.addAttribute("empty", "No services on this date.");
        return "calendar/month";
    }

    @GetMapping("/sermons")
    String sermons(@RequestParam(required = false) String ym, @RequestParam(required = false) String day, Model m) {
        m.addAttribute("mv", calendar.sermons(month(ym), day(day)));
        m.addAttribute("base", "/sermons");
        m.addAttribute("heading", "Sermons");
        m.addAttribute("intro", "Days with a sermon are marked. Choose a day, or browse the month below.");
        m.addAttribute("empty", "No sermons recorded for this period.");
        return "calendar/month";
    }

    /** Bad input in the address bar is ignored, never an error page. */
    private static YearMonth month(String s) {
        try {
            return s == null || s.isBlank() ? null : YearMonth.parse(s);
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static LocalDate day(String s) {
        try {
            return s == null || s.isBlank() ? null : LocalDate.parse(s);
        } catch (DateTimeException e) {
            return null;
        }
    }
}
