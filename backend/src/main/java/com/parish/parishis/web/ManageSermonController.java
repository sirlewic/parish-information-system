package com.parish.parishis.web;

import com.parish.parishis.domain.entity.Sermon;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.SermonService;
import com.parish.parishis.service.ServiceOrderService;
import com.parish.parishis.service.ServicePermissions;
import com.parish.parishis.web.form.SermonForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Sermon title, preacher and notes for one service (Secretary, Vicar, Curate). */
@Controller
@RequestMapping("/manage/services/{id:\\d+}/sermon")
@RequiredArgsConstructor
class ManageSermonController {

    private final SermonService sermons;
    private final ServiceOrderService orders;
    private final ServicePermissions permissions;

    @GetMapping
    String form(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        return view(id, null, me, m);
    }

    @PostMapping
    String save(@PathVariable Integer id, @Valid @ModelAttribute("form") SermonForm form, BindingResult br,
                @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        require(me);
        if (br.hasErrors()) {
            return view(id, form, me, m);
        }
        sermons.save(id, form, me);
        ra.addFlashAttribute("ok", "Sermon notes saved.");
        return "redirect:/manage/services/" + id + "/sermon";
    }

    private String view(Integer id, SermonForm form, ParishUserDetails me, Model m) {
        require(me);
        m.addAttribute("svc", orders.load(id));
        if (form == null) {
            form = new SermonForm();
            Sermon existing = sermons.find(id).orElse(null);
            if (existing != null) {
                form.setSermonTitle(existing.getSermonTitle());
                form.setPreacher(existing.getPreacher());
                form.setNotes(existing.getNotes());
            }
        }
        m.addAttribute("form", form);
        return "manage/services/sermon";
    }

    private void require(ParishUserDetails me) {
        if (!permissions.canEditSermon(me)) {
            throw new AccessDeniedException("Not allowed to edit sermon notes");
        }
    }
}
