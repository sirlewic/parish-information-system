package com.parish.parishis.service;

import com.parish.parishis.audit.AuditEntry;
import com.parish.parishis.audit.AuditService;
import com.parish.parishis.domain.entity.ExpenseCategory;
import com.parish.parishis.domain.entity.SpendingRecord;
import com.parish.parishis.domain.entity.WeeklyCollection;
import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.domain.enums.AuditModule;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.repository.ExpenseCategoryRepository;
import com.parish.parishis.repository.SpendingRecordRepository;
import com.parish.parishis.repository.WeeklyCollectionRepository;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.web.form.CollectionForm;
import com.parish.parishis.web.form.SpendingForm;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/**
 * Church finance: the weekly collection TOTAL and spending. Nothing here records who gave.
 *
 *  - Record, edit, delete: the Secretary only (canRecord).
 *  - View and summaries: Secretary, Vicar, Curate (canView).
 *  - Every change is written to the audit log with the old and new values.
 */
@Service
@RequiredArgsConstructor
public class FinanceService {

    public record SpendingRow(Integer id, LocalDate date, String category, String description,
                              String payee, String voucherRef, BigDecimal amount) {}

    public record CategoryTotal(String category, BigDecimal total) {}

    public record Summary(YearMonth month, List<WeeklyCollection> collections, List<SpendingRow> spending,
                          BigDecimal income, BigDecimal spent, BigDecimal balance, List<CategoryTotal> byCategory) {}

    private final WeeklyCollectionRepository collections;
    private final SpendingRecordRepository spending;
    private final ExpenseCategoryRepository categories;
    private final AuditService audit;

    public boolean canView(ParishUserDetails me) {
        return me != null && (me.getRole() == Role.SECRETARY || me.getRole() == Role.VICAR || me.getRole() == Role.CURATE);
    }

    public boolean canRecord(ParishUserDetails me) {
        return me != null && me.getRole() == Role.SECRETARY;
    }

    // ---------------------------------------------------------------- reading

    @Transactional(readOnly = true)
    public Summary summary(YearMonth ym, ParishUserDetails me) {
        requireView(me);
        LocalDate from = ym.atDay(1), to = ym.atEndOfMonth();
        List<WeeklyCollection> cs = collections.findByWeekStartDateBetweenOrderByWeekStartDateDesc(from, to);
        List<SpendingRow> rows = spending.findBySpendDateBetweenOrderBySpendDateDesc(from, to).stream()
                .map(s -> new SpendingRow(s.getId(), s.getSpendDate(), s.getCategory().getCategoryName(),
                        s.getDescription(), s.getPayee(), s.getVoucherRef(), s.getAmount()))
                .toList();
        BigDecimal income = cs.stream().map(WeeklyCollection::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal spent = rows.stream().map(SpendingRow::amount).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, BigDecimal> perCategory = new TreeMap<>();
        for (SpendingRow r : rows) {
            perCategory.merge(r.category(), r.amount(), BigDecimal::add);
        }
        List<CategoryTotal> byCat = perCategory.entrySet().stream()
                .map(e -> new CategoryTotal(e.getKey(), e.getValue()))
                .sorted((a, b) -> b.total().compareTo(a.total()))
                .toList();
        return new Summary(ym, cs, rows, income, spent, income.subtract(spent), byCat);
    }

    @Transactional(readOnly = true)
    public List<ExpenseCategory> categories(ParishUserDetails me) {
        requireView(me);
        return categories.findAllByOrderByCategoryName();
    }

    @Transactional(readOnly = true)
    public WeeklyCollection collection(Integer id, ParishUserDetails me) {
        requireView(me);
        return collections.findById(id).orElseThrow(() -> new NoSuchElementException("Collection " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public SpendingForm spendingForm(Integer id, ParishUserDetails me) {
        requireView(me);
        SpendingRecord s = spending.findById(id).orElseThrow(() -> new NoSuchElementException("Spending " + id + " not found"));
        SpendingForm f = new SpendingForm();
        f.setCategoryId(s.getCategory().getId());
        f.setSpendDate(s.getSpendDate());
        f.setDescription(s.getDescription());
        f.setAmount(s.getAmount());
        f.setPayee(s.getPayee());
        f.setVoucherRef(s.getVoucherRef());
        return f;
    }

    // ---------------------------------------------------------------- collections

    @Transactional
    public void saveCollection(Integer id, CollectionForm f, ParishUserDetails me) {
        requireRecord(me);
        if (f.getWeekStartDate().isAfter(LocalDate.now().plusDays(7))) {
            throw new ServiceException("That week has not started yet.");
        }
        Optional<WeeklyCollection> same = collections.findByWeekStartDate(f.getWeekStartDate());
        if (same.isPresent() && !same.get().getId().equals(id)) {
            throw new ServiceException("A total for that week is already recorded. Edit it instead of adding another.");
        }
        WeeklyCollection c = id == null ? new WeeklyCollection()
                : collections.findById(id).orElseThrow(() -> new NoSuchElementException("Collection " + id + " not found"));
        Map<String, Object> before = id == null ? null : snapshot(c);
        c.setWeekStartDate(f.getWeekStartDate());
        c.setTotalAmount(f.getTotalAmount());
        c.setNotes(blank(f.getNotes()));
        if (id == null) {
            c.setRecordedBy(me.getId());
        }
        c = collections.save(c);
        audit.record(AuditEntry.builder().module(AuditModule.FINANCE)
                .action(id == null ? AuditAction.CREATE : AuditAction.UPDATE)
                .tableName("weekly_collections").recordId(c.getId()).oldValue(before).newValue(snapshot(c))
                .description((id == null ? "Weekly collection recorded: " : "Weekly collection corrected: ")
                        + c.getWeekStartDate() + " total " + c.getTotalAmount()).build());
    }

    @Transactional
    public void deleteCollection(Integer id, ParishUserDetails me) {
        requireRecord(me);
        WeeklyCollection c = collections.findById(id).orElseThrow(() -> new NoSuchElementException("Collection " + id + " not found"));
        Map<String, Object> before = snapshot(c);
        collections.delete(c);
        audit.record(AuditEntry.builder().module(AuditModule.FINANCE).action(AuditAction.DELETE)
                .tableName("weekly_collections").recordId(id).oldValue(before)
                .description("Weekly collection deleted: " + c.getWeekStartDate()).build());
    }

    // ---------------------------------------------------------------- spending

    @Transactional
    public void saveSpending(Integer id, SpendingForm f, ParishUserDetails me) {
        requireRecord(me);
        if (f.getSpendDate().isAfter(LocalDate.now())) {
            throw new ServiceException("The date cannot be in the future.");
        }
        ExpenseCategory cat = categories.findById(f.getCategoryId())
                .orElseThrow(() -> new ServiceException("Choose a category from the list."));
        SpendingRecord s = id == null ? new SpendingRecord()
                : spending.findById(id).orElseThrow(() -> new NoSuchElementException("Spending " + id + " not found"));
        Map<String, Object> before = id == null ? null : snapshot(s);
        s.setCategory(cat);
        s.setSpendDate(f.getSpendDate());
        s.setDescription(blank(f.getDescription()));
        s.setAmount(f.getAmount());
        s.setPayee(blank(f.getPayee()));
        s.setVoucherRef(blank(f.getVoucherRef()));
        if (id == null) {
            s.setRecordedBy(me.getId());
        }
        s = spending.save(s);
        audit.record(AuditEntry.builder().module(AuditModule.FINANCE)
                .action(id == null ? AuditAction.CREATE : AuditAction.UPDATE)
                .tableName("spending_records").recordId(s.getId()).oldValue(before).newValue(snapshot(s))
                .description((id == null ? "Spending recorded: " : "Spending corrected: ") + cat.getCategoryName() + " " + s.getAmount()).build());
    }

    @Transactional
    public void deleteSpending(Integer id, ParishUserDetails me) {
        requireRecord(me);
        SpendingRecord s = spending.findById(id).orElseThrow(() -> new NoSuchElementException("Spending " + id + " not found"));
        Map<String, Object> before = snapshot(s);
        spending.delete(s);
        audit.record(AuditEntry.builder().module(AuditModule.FINANCE).action(AuditAction.DELETE)
                .tableName("spending_records").recordId(id).oldValue(before)
                .description("Spending deleted: " + s.getSpendDate() + " " + s.getAmount()).build());
    }

    // ---------------------------------------------------------------- categories

    @Transactional
    public void addCategory(String name, ParishUserDetails me) {
        requireRecord(me);
        String n = name == null ? "" : name.trim();
        if (n.length() < 2 || n.length() > 60) {
            throw new ServiceException("A category name is 2 to 60 characters.");
        }
        if (categories.findByCategoryNameIgnoreCase(n).isPresent()) {
            throw new ServiceException("That category already exists.");
        }
        ExpenseCategory c = new ExpenseCategory();
        c.setCategoryName(n);
        c = categories.save(c);
        audit.record(AuditEntry.builder().module(AuditModule.FINANCE).action(AuditAction.CREATE)
                .tableName("expense_categories").recordId(c.getId()).newValue(Map.of("category_name", n))
                .description("Spending category added: " + n).build());
    }

    // ------------------------------------------------------------------

    private void requireView(ParishUserDetails me) {
        if (!canView(me)) throw new AccessDeniedException("Not allowed to view finance");
    }

    private void requireRecord(ParishUserDetails me) {
        if (!canRecord(me)) throw new AccessDeniedException("Not allowed to record finance");
    }

    private static String blank(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static Map<String, Object> snapshot(WeeklyCollection c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("week_start_date", String.valueOf(c.getWeekStartDate()));
        m.put("total_amount", String.valueOf(c.getTotalAmount()));
        m.put("notes", c.getNotes());
        return m;
    }

    private static Map<String, Object> snapshot(SpendingRecord s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("category", s.getCategory() == null ? null : s.getCategory().getCategoryName());
        m.put("spend_date", String.valueOf(s.getSpendDate()));
        m.put("description", s.getDescription());
        m.put("amount", String.valueOf(s.getAmount()));
        m.put("payee", s.getPayee());
        m.put("voucher_ref", s.getVoucherRef());
        return m;
    }
}
