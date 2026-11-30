package com.parish.parishis.service;

import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.enums.CertificateStatus;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.repository.UserRepository;
import com.parish.parishis.security.ParishUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The numbers on the signed-in home screen. Each role sees the ones that matter to it; add a card by adding a block in stats(). */
@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class DashboardService {

    /** One card on the dashboard. href may be null. */
    public record Stat(String label, String value, String hint, String href) {}

    private final ServiceBrowseService browse;
    private final NoticeService notices;
    private final SuggestionService suggestions;
    private final ServicePermissions permissions;
    private final FinanceService finance;
    private final CertificateService certificates;
    private final CertificatePermissions certPerms;
    private final UserRepository users;

    @Transactional(readOnly = true)
    public List<Stat> stats(ParishUserDetails me) {
        List<Stat> s = new ArrayList<>();
        List<Service> next = browse.upcoming();
        s.add(new Stat("Next service",
                next.isEmpty() ? "None" : next.get(0).getServiceDate().getDayOfMonth() + " " + next.get(0).getServiceDate().getMonth().toString().substring(0, 3),
                next.isEmpty() ? "Nothing published yet" : next.get(0).getTitle(), "/services"));
        s.add(new Stat("Notices showing now", String.valueOf(notices.countActiveFor(me)), "On the notice board", "/notices"));
        if (permissions.canReviewSuggestions(me)) {
            long n = suggestions.pendingCount();
            s.add(new Stat("Suggestions to review", String.valueOf(n), n == 0 ? "All caught up" : "Waiting for you", "/manage/suggestions"));
        }
        if (finance.canView(me)) {
            var sum = finance.summary(YearMonth.now(), me);
            // Locale.ENGLISH so the thousands separator is always a comma, whatever the server's language is.
            s.add(new Stat("Collections this month", "KES " + String.format(Locale.ENGLISH, "%,.0f", sum.income()), "Weekly totals only", "/finance"));
        }
        if (certPerms.canAuthorise(me)) {
            long n = certificates.count(CertificateStatus.PENDING, me);
            s.add(new Stat("Certificates to authorise", String.valueOf(n), n == 0 ? "All caught up" : "Waiting for you", "/certificates?status=PENDING"));
        } else if (certPerms.canRecord(me)) {
            long n = certificates.count(CertificateStatus.AUTHORISED, me);
            s.add(new Stat("Certificates to print", String.valueOf(n), n == 0 ? "Nothing waiting" : "Authorised by the Vicar", "/certificates?status=AUTHORISED"));
        }
        if (me.getRole() == Role.SECRETARY) {
            long n = users.countByRoleAndVerified(Role.CONGREGANT, false);
            s.add(new Stat("Members to verify", String.valueOf(n), n == 0 ? "All caught up" : "Waiting in Accounts", "/accounts"));
        }
        return s;
    }
}
