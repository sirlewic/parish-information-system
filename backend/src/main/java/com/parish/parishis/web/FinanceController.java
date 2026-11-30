package com.parish.parishis.web;

import com.parish.parishis.domain.entity.WeeklyCollection;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.FinanceService;
import com.parish.parishis.service.ServiceException;
import com.parish.parishis.web.form.CollectionForm;
import com.parish.parishis.web.form.SpendingForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.YearMonth;

/** Finance screens. Viewing: Secretary, Vicar, Curate. Changing: Secretary only (FinanceService decides). */
@Controller
@RequestMapping("/finance")
@RequiredArgsConstructor
class FinanceController {

    private final FinanceService finance;

    @GetMapping
    String month(@RequestParam(required = false) String ym, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        YearMonth month = parse(ym);
        m.addAttribute("s", finance.summary(month, me));
        m.addAttribute("prev", month.minusMonths(1));
        m.addAttribute("next", month.isBefore(YearMonth.now()) ? month.plusMonths(1) : null);
        m.addAttribute("canRecord", finance.canRecord(me));
        m.addAttribute("categories", finance.categories(me));
        return "finance/index";
    }

    // ---- weekly collection ----
    @GetMapping("/collections/new")
    String newCollection(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        CollectionForm f = new CollectionForm();
        f.setWeekStartDate(LocalDate.now().minusDays(LocalDate.now().getDayOfWeek().getValue() % 7));   // last Sunday
        return collectionView(null, f, me, m);
    }

    @PostMapping("/collections")
    String createCollection(@Valid @ModelAttribute("form") CollectionForm form, BindingResult br,
                            @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveCollection(null, form, br, me, m, ra);
    }

    @GetMapping("/collections/{id:\\d+}")
    String editCollection(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        WeeklyCollection c = finance.collection(id, me);
        CollectionForm f = new CollectionForm();
        f.setWeekStartDate(c.getWeekStartDate());
        f.setTotalAmount(c.getTotalAmount());
        f.setNotes(c.getNotes());
        return collectionView(id, f, me, m);
    }

    @PostMapping("/collections/{id:\\d+}")
    String updateCollection(@PathVariable Integer id, @Valid @ModelAttribute("form") CollectionForm form, BindingResult br,
                            @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveCollection(id, form, br, me, m, ra);
    }

    @PostMapping("/collections/{id:\\d+}/delete")
    String deleteCollection(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        finance.deleteCollection(id, me);
        ra.addFlashAttribute("ok", "Weekly total deleted.");
        return "redirect:/finance";
    }

    // ---- spending ----
    @GetMapping("/spending/new")
    String newSpending(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        SpendingForm f = new SpendingForm();
        f.setSpendDate(LocalDate.now());
        return spendingView(null, f, me, m);
    }

    @PostMapping("/spending")
    String createSpending(@Valid @ModelAttribute("form") SpendingForm form, BindingResult br,
                          @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveSpending(null, form, br, me, m, ra);
    }

    @GetMapping("/spending/{id:\\d+}")
    String editSpending(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        return spendingView(id, finance.spendingForm(id, me), me, m);
    }

    @PostMapping("/spending/{id:\\d+}")
    String updateSpending(@PathVariable Integer id, @Valid @ModelAttribute("form") SpendingForm form, BindingResult br,
                          @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveSpending(id, form, br, me, m, ra);
    }

    @PostMapping("/spending/{id:\\d+}/delete")
    String deleteSpending(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        finance.deleteSpending(id, me);
        ra.addFlashAttribute("ok", "Spending record deleted.");
        return "redirect:/finance";
    }

    // ---- categories ----
    @PostMapping("/categories")
    String addCategory(@RequestParam String name, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            finance.addCategory(name, me);
            ra.addFlashAttribute("ok", "Category added.");
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/finance";
    }

    // ------------------------------------------------------------------

    private String saveCollection(Integer id, CollectionForm form, BindingResult br, ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                finance.saveCollection(id, form, me);
                ra.addFlashAttribute("ok", "Weekly total saved.");
                return "redirect:/finance?ym=" + YearMonth.from(form.getWeekStartDate());
            } catch (ServiceException e) {
                br.reject("finance", e.getMessage());
            }
        }
        return collectionView(id, form, me, m);
    }

    private String saveSpending(Integer id, SpendingForm form, BindingResult br, ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                finance.saveSpending(id, form, me);
                ra.addFlashAttribute("ok", "Spending saved.");
                return "redirect:/finance?ym=" + YearMonth.from(form.getSpendDate());
            } catch (ServiceException e) {
                br.reject("finance", e.getMessage());
            }
        }
        return spendingView(id, form, me, m);
    }

    private String collectionView(Integer id, CollectionForm f, ParishUserDetails me, Model m) {
        m.addAttribute("id", id);
        m.addAttribute("form", f);
        m.addAttribute("canRecord", finance.canRecord(me));
        return "finance/collection";
    }

    private String spendingView(Integer id, SpendingForm f, ParishUserDetails me, Model m) {
        m.addAttribute("id", id);
        m.addAttribute("form", f);
        m.addAttribute("categories", finance.categories(me));
        m.addAttribute("canRecord", finance.canRecord(me));
        return "finance/spending";
    }

    private static YearMonth parse(String ym) {
        try {
            YearMonth v = ym == null || ym.isBlank() ? YearMonth.now() : YearMonth.parse(ym);
            return v.isAfter(YearMonth.now()) ? YearMonth.now() : v;
        } catch (RuntimeException e) {
            return YearMonth.now();
        }
    }
}
