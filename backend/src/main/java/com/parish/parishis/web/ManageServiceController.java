package com.parish.parishis.web;

import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.enums.Role;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.RunSheetService;
import com.parish.parishis.service.ServiceBrowseService;
import com.parish.parishis.service.ServiceException;
import com.parish.parishis.service.ServiceOrderService;
import com.parish.parishis.service.ServicePermissions;
import com.parish.parishis.service.ServiceTemplateService;
import com.parish.parishis.web.form.ReadingForm;
import com.parish.parishis.web.form.ServiceForm;
import com.parish.parishis.web.form.SongForm;
import com.parish.parishis.web.form.TemplateNameForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;

/**
 * Staff screens for service orders. SecurityConfig lets the five service roles in;
 * ServicePermissions and ServiceOrderService decide who may actually change what.
 */
@Controller
@RequestMapping("/manage/services")
@RequiredArgsConstructor
class ManageServiceController {

    private final ServiceOrderService orders;
    private final ServiceTemplateService templates;
    private final ServiceBrowseService browse;
    private final ServicePermissions permissions;
    private final RunSheetService runSheets;

    @GetMapping
    String list(@RequestParam(defaultValue = "0") int page, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("page", browse.staffList(page));
        m.addAttribute("canDefine", permissions.canDefine(me));
        return "manage/services/list";
    }

    // ------------------------------------------------------------ create / edit details

    /**
     * /new = blank service. /new?template=3 = the same page pre-filled from template 3.
     */
    @GetMapping("/new")
    String newForm(@RequestParam(required = false) Integer template,
                   @AuthenticationPrincipal ParishUserDetails me, Model m) {
        requireDefine(me);
        return newView(template != null ? templates.prefill(template) : new ServiceForm(), m);
    }

    @PostMapping
    String create(@Valid @ModelAttribute("form") ServiceForm form, BindingResult br,
                  @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        requireDefine(me);
        if (br.hasErrors()) {
            return newView(form, m);
        }
        Service s = orders.create(form, me);
        ra.addFlashAttribute("ok", "Service saved as a draft. Check it, then publish it when it is ready.");
        return "redirect:/manage/services/" + s.getId();
    }

    @GetMapping("/{id:\\d+}")
    String edit(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        return editView(id, null, me, m);
    }

    @PostMapping("/{id:\\d+}")
    String update(@PathVariable Integer id, @Valid @ModelAttribute("form") ServiceForm form, BindingResult br,
                  @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        requireDefine(me);
        if (br.hasErrors()) {
            return editView(id, form, me, m);
        }
        orders.update(id, form, me);
        ra.addFlashAttribute("ok", "Service details saved.");
        return "redirect:/manage/services/" + id;
    }

    @PostMapping("/{id:\\d+}/published")
    String published(@PathVariable Integer id, @RequestParam boolean value,
                     @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        orders.setPublished(id, value, me);
        ra.addFlashAttribute("ok", value ? "Published. It now appears on the public service list and calendar." : "Unpublished. It is hidden from the public.");
        return "redirect:/manage/services/" + id;
    }

    /**
     * Vicar only: reopen a closed service for another 7 days.
     */
    @PostMapping("/{id:\\d+}/reopen")
    String reopen(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        orders.reopen(id, me);
        ra.addFlashAttribute("ok", "Reopened. It can be edited for another 7 days.");
        return "redirect:/manage/services/" + id;
    }

    /**
     * "Save as template" from an existing service.
     */
    @PostMapping("/{id:\\d+}/save-template")
    String saveTemplate(@PathVariable Integer id, @Valid @ModelAttribute TemplateNameForm templateName, BindingResult br,
                        @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("error", br.getFieldErrors().get(0).getDefaultMessage());
        } else {
            try {
                templates.saveFromService(id, templateName.getName(), me);
                ra.addFlashAttribute("ok", "Template saved. Use it from New service.");
            } catch (ServiceException e) {
                ra.addFlashAttribute("error", e.getMessage());
            }
        }
        return "redirect:/manage/services/" + id;
    }

    // ------------------------------------------------------------ readings

    @PostMapping("/{id:\\d+}/readings")
    String addReading(@PathVariable Integer id, @Valid @ModelAttribute("readingForm") ReadingForm form, BindingResult br,
                      @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("error", br.getFieldErrors().get(0).getDefaultMessage());
        } else {
            orders.addReading(id, form, me);
        }
        return "redirect:/manage/services/" + id + "#readings";
    }

    @PostMapping("/readings/{rid:\\d+}/delete")
    String deleteReading(@PathVariable Integer rid, @AuthenticationPrincipal ParishUserDetails me) {
        return "redirect:/manage/services/" + orders.deleteReading(rid, me) + "#readings";
    }

    @PostMapping("/readings/{rid:\\d+}/move")
    String moveReading(@PathVariable Integer rid, @RequestParam String dir, @AuthenticationPrincipal ParishUserDetails me) {
        return "redirect:/manage/services/" + orders.moveReading(rid, "up".equals(dir), me) + "#readings";
    }

    // ------------------------------------------------------------ songs

    @PostMapping("/{id:\\d+}/songs")
    String addSong(@PathVariable Integer id, @Valid @ModelAttribute("songForm") SongForm form, BindingResult br,
                   @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("error", br.getFieldErrors().get(0).getDefaultMessage());
        } else {
            orders.addSong(id, form, me);
        }
        return "redirect:/manage/services/" + id + "#songs";
    }

    @PostMapping("/songs/{sid:\\d+}/delete")
    String deleteSong(@PathVariable Integer sid, @AuthenticationPrincipal ParishUserDetails me) {
        return "redirect:/manage/services/" + orders.deleteSong(sid, me) + "#songs";
    }

    @PostMapping("/songs/{sid:\\d+}/move")
    String moveSong(@PathVariable Integer sid, @RequestParam String dir, @AuthenticationPrincipal ParishUserDetails me) {
        return "redirect:/manage/services/" + orders.moveSong(sid, "up".equals(dir), me) + "#songs";
    }

    // ------------------------------------------------------------ run sheet (Media team)

    @GetMapping("/{id:\\d+}/run-sheet")
    String runSheet(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        requireRunSheet(me);
        m.addAttribute("sheet", runSheets.build(id));
        return "manage/services/run-sheet";
    }

    @GetMapping("/{id:\\d+}/run-sheet.txt")
    ResponseEntity<byte[]> runSheetText(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me) {
        requireRunSheet(me);
        RunSheetService.RunSheet sheet = runSheets.build(id);
        if (me.getRole() == Role.MEDIA_TEAM) {
            orders.markRunSheetTaken(id, me);          // logged, and the service shows "Run sheet taken"
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"run-sheet-" + sheet.service().getServiceDate() + ".txt\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(sheet.toText().getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------------------ helpers

    private String newView(ServiceForm form, Model m) {
        m.addAttribute("form", form);
        m.addAttribute("svc", null);
        m.addAttribute("canDefine", true);
        m.addAttribute("templateChoices", templates.names());
        return "manage/services/edit";
    }

    private String editView(Integer id, ServiceForm form, ParishUserDetails me, Model m) {
        Service s = orders.load(id);
        m.addAttribute("svc", s);
        m.addAttribute("form", form != null ? form : toForm(s));
        m.addAttribute("readingForm", new ReadingForm());
        m.addAttribute("songForm", new SongForm());
        m.addAttribute("templateName", new TemplateNameForm());
        m.addAttribute("readings", browse.readings(id));
        m.addAttribute("songs", browse.songs(id));
        boolean locked = permissions.isLocked(s);      // 7 days after the service date, unless the Vicar reopened it
        m.addAttribute("locked", locked);
        m.addAttribute("canReopen", locked && me.getRole() == Role.VICAR);
        m.addAttribute("canDefine", !locked && permissions.canDefine(me));
        m.addAttribute("canPublish", !locked && permissions.canPublish(me));
        m.addAttribute("canSongs", !locked && permissions.canEnterSongs(me));
        m.addAttribute("canSermon", !locked && permissions.canEditSermon(me));
        m.addAttribute("canRunSheet", permissions.canViewRunSheet(me));
        m.addAttribute("takenBy", browse.nameOf(s.getRunSheetTakenBy(), "a team member"));
        return "manage/services/edit";
    }

    private static ServiceForm toForm(Service s) {
        ServiceForm f = new ServiceForm();
        f.setServiceDate(s.getServiceDate());
        f.setStartTime(s.getStartTime());
        f.setServiceType(s.getServiceType());
        f.setTitle(s.getTitle());
        f.setLiturgicalName(s.getLiturgicalName());
        f.setCollectOfDay(s.getCollectOfDay());
        return f;
    }

    private void requireDefine(ParishUserDetails me) {
        if (!permissions.canDefine(me)) {
            throw new AccessDeniedException("Not allowed to define services");
        }
    }

    private void requireRunSheet(ParishUserDetails me) {
        if (!permissions.canViewRunSheet(me)) {
            throw new AccessDeniedException("Not allowed to view the run sheet");
        }
    }
}
