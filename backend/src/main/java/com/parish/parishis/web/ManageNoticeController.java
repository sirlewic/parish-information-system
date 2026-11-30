package com.parish.parishis.web;

import com.parish.parishis.domain.entity.Notice;
import com.parish.parishis.domain.enums.NoticeVisibility;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.NoticeService;
import com.parish.parishis.service.ServiceException;
import com.parish.parishis.storage.StorageException;
import com.parish.parishis.web.form.NoticeForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/** Staff screens for notices (Vicar, Curate, Secretary). The rule itself lives in NoticeService.canManage. */
@Controller
@RequestMapping("/manage/notices")
@RequiredArgsConstructor
class ManageNoticeController {

    private final NoticeService notices;

    @GetMapping
    String list(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("notices", notices.all(me));
        m.addAttribute("today", LocalDate.now());
        return "manage/notices/list";
    }

    @GetMapping("/new")
    String newForm(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        NoticeForm f = new NoticeForm();
        f.setStartDate(LocalDate.now());
        f.setEndDate(LocalDate.now().plusDays(14));
        return view(null, f, me, m);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") NoticeForm form, BindingResult br,
                  @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                notices.create(form, me);
                ra.addFlashAttribute("ok", "Notice posted.");
                return "redirect:/manage/notices";
            } catch (ServiceException | StorageException e) {
                br.reject("notice", e.getMessage());
            }
        }
        return view(null, form, me, m);
    }

    @GetMapping("/{id:\\d+}")
    String editForm(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        Notice n = notices.get(id, me);
        NoticeForm f = new NoticeForm();
        f.setTitle(n.getTitle());
        f.setBody(n.getBody());
        f.setVisibility(n.getVisibility());
        f.setStartDate(n.getStartDate());
        f.setEndDate(n.getEndDate());
        return view(n, f, me, m);
    }

    @PostMapping("/{id:\\d+}")
    String update(@PathVariable Integer id, @Valid @ModelAttribute("form") NoticeForm form, BindingResult br,
                  @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                notices.update(id, form, me);
                ra.addFlashAttribute("ok", "Notice saved.");
                return "redirect:/manage/notices";
            } catch (ServiceException | StorageException e) {
                br.reject("notice", e.getMessage());
            }
        }
        return view(notices.get(id, me), form, me, m);
    }

    @PostMapping("/{id:\\d+}/delete")
    String delete(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        notices.delete(id, me);
        ra.addFlashAttribute("ok", "Notice deleted.");
        return "redirect:/manage/notices";
    }

    private String view(Notice existing, NoticeForm form, ParishUserDetails me, Model m) {
        m.addAttribute("notice", existing);
        m.addAttribute("form", form);
        m.addAttribute("levels", NoticeVisibility.values());
        return "manage/notices/edit";
    }
}
