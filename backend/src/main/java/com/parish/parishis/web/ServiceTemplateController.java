package com.parish.parishis.web;

import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.ServicePermissions;
import com.parish.parishis.service.ServiceTemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** The template list: use one to start a service, or delete one. New templates are saved from a service's own page. */
@Controller
@RequestMapping("/manage/services/templates")
@RequiredArgsConstructor
class ServiceTemplateController {

    private final ServiceTemplateService templates;
    private final ServicePermissions permissions;

    @GetMapping
    String list(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        if (!permissions.canDefine(me)) {
            throw new AccessDeniedException("Not allowed to manage templates");
        }
        m.addAttribute("templates", templates.list());
        return "manage/services/templates";
    }

    @PostMapping("/{id:\\d+}/delete")
    String delete(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        templates.delete(id, me);
        ra.addFlashAttribute("ok", "Template deleted. Services already created from it are not affected.");
        return "redirect:/manage/services/templates";
    }
}
