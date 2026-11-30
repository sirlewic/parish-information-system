package com.parish.parishis.service;

import com.parish.parishis.repository.SermonRepository;
import com.parish.parishis.repository.ServiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiFunction;

/**
 * Builds the month grid for the public calendars (services and sermons).
 * The grid runs Monday to Sunday, shows several entries per day in time order, and only lets visitors
 * move between the first month that has an entry and the latest month that has one (never earlier than this month).
 */
@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class CalendarService {

    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    private final ServiceRepository services;
    private final SermonRepository sermons;

    /** One line on the calendar: a service, or the sermon of a service. */
    public record Item(LocalDate date, Integer serviceId, String title, String time, String sub) {}

    public record Cell(LocalDate date, boolean inMonth, boolean today, boolean selected, List<Item> items) {}

    public record MonthView(YearMonth month, YearMonth prev, YearMonth next, List<YearMonth> months,
                            List<List<Cell>> weeks, List<Item> listed, LocalDate selected) {}

    @Transactional(readOnly = true)
    public MonthView services(YearMonth requested, LocalDate selected) {
        return build(requested, selected, services.firstPublishedDate(), services.lastPublishedDate(),
                (from, to) -> services.findPublishedBetween(from, to).stream()
                        .map(s -> new Item(s.getServiceDate(), s.getId(), s.getTitle(),
                                s.getStartTime().format(HOUR), s.getLiturgicalName()))
                        .toList());
    }

    @Transactional(readOnly = true)
    public MonthView sermons(YearMonth requested, LocalDate selected) {
        return build(requested, selected, sermons.firstPublishedDate(), sermons.lastPublishedDate(),
                (from, to) -> sermons.findPublishedBetween(from, to).stream()
                        .map(v -> new Item(v.getService().getServiceDate(), v.getService().getId(), v.getSermonTitle(),
                                v.getService().getStartTime().format(HOUR), v.getPreacher()))
                        .toList());
    }

    private MonthView build(YearMonth requested, LocalDate selected, LocalDate min, LocalDate max,
                            BiFunction<LocalDate, LocalDate, List<Item>> loader) {
        YearMonth now = YearMonth.now();
        YearMonth last = max == null ? now : YearMonth.from(max);
        if (last.isBefore(now)) {
            last = now;
        }
        YearMonth first = min == null ? now : YearMonth.from(min);
        if (first.isAfter(last)) {
            first = last;
        }
        YearMonth ym = clamp(requested == null ? now : requested, first, last);

        Map<LocalDate, List<Item>> byDay = new TreeMap<>();
        List<Item> monthItems = loader.apply(ym.atDay(1), ym.atEndOfMonth());
        for (Item it : monthItems) {
            byDay.computeIfAbsent(it.date(), d -> new ArrayList<>()).add(it);
        }

        boolean selectedInMonth = selected != null && YearMonth.from(selected).equals(ym);
        LocalDate gridStart = ym.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate gridEnd = ym.atEndOfMonth().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
        LocalDate today = LocalDate.now();

        List<List<Cell>> weeks = new ArrayList<>();
        List<Cell> week = new ArrayList<>();
        for (LocalDate d = gridStart; !d.isAfter(gridEnd); d = d.plusDays(1)) {
            boolean in = YearMonth.from(d).equals(ym);
            week.add(new Cell(d, in, d.equals(today), selectedInMonth && d.equals(selected),
                    in ? byDay.getOrDefault(d, List.of()) : List.of()));
            if (week.size() == 7) {
                weeks.add(week);
                week = new ArrayList<>();
            }
        }

        List<YearMonth> months = new ArrayList<>();
        for (YearMonth m = last; !m.isBefore(first); m = m.minusMonths(1)) {
            months.add(m);
        }

        List<Item> listed = selectedInMonth ? byDay.getOrDefault(selected, List.of()) : monthItems;
        return new MonthView(ym,
                ym.isAfter(first) ? ym.minusMonths(1) : null,
                ym.isBefore(last) ? ym.plusMonths(1) : null,
                months, weeks, listed, selectedInMonth ? selected : null);
    }

    private static YearMonth clamp(YearMonth ym, YearMonth first, YearMonth last) {
        return ym.isBefore(first) ? first : ym.isAfter(last) ? last : ym;
    }
}
