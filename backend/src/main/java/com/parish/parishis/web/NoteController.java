package com.parish.parishis.web;

import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.PersonalNoteService;
import com.parish.parishis.service.ServiceException;
import com.parish.parishis.web.form.NoteForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Private notes for the signed-in account holder. Ownership is enforced in PersonalNoteService. */
@Controller
@RequestMapping("/notes")
@RequiredArgsConstructor
class NoteController {

    private final PersonalNoteService notes;

    @GetMapping
    String list(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        return listView(new NoteForm(), me, m);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") NoteForm form, BindingResult br,
                  @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                notes.create(form, me);
                ra.addFlashAttribute("ok", "Note saved.");
                return "redirect:/notes";
            } catch (ServiceException e) {
                br.reject("note", e.getMessage());
            }
        }
        return listView(form, me, m);
    }

    @GetMapping("/{id:\\d+}")
    String edit(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        return editView(id, notes.form(id, me), m);
    }

    @PostMapping("/{id:\\d+}")
    String update(@PathVariable Integer id, @Valid @ModelAttribute("form") NoteForm form, BindingResult br,
                  @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                notes.update(id, form, me);
                ra.addFlashAttribute("ok", "Note saved.");
                return "redirect:/notes";
            } catch (ServiceException e) {
                br.reject("note", e.getMessage());
            }
        }
        return editView(id, form, m);
    }

    @PostMapping("/{id:\\d+}/delete")
    String delete(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        notes.delete(id, me);
        ra.addFlashAttribute("ok", "Note deleted.");
        return "redirect:/notes";
    }

    // ------------------------------------------------------------------

    private String listView(NoteForm form, ParishUserDetails me, Model m) {
        m.addAttribute("form", form);
        m.addAttribute("rows", notes.mine(me));
        m.addAttribute("choices", notes.serviceChoices(form.getServiceId()));
        return "notes/list";
    }

    private String editView(Integer id, NoteForm form, Model m) {
        m.addAttribute("id", id);
        m.addAttribute("form", form);
        m.addAttribute("choices", notes.serviceChoices(form.getServiceId()));
        return "notes/edit";
    }
}
