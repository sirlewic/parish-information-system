package com.parish.parishis.web;

import com.parish.parishis.domain.enums.CertificateType;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.CertificatePermissions;
import com.parish.parishis.service.CertificateService;
import com.parish.parishis.service.SacramentService;
import com.parish.parishis.service.ServiceException;
import com.parish.parishis.web.form.BaptismForm;
import com.parish.parishis.web.form.ConfirmationForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Baptism and confirmation registers. Everything here is audited in SacramentService. */
@Controller
@RequestMapping("/records")
@RequiredArgsConstructor
class RecordsController {

    private final SacramentService records;
    private final CertificateService certificates;
    private final CertificatePermissions perms;

    @GetMapping
    String index(@RequestParam(defaultValue = "baptisms") String tab, @RequestParam(required = false) String q,
                 @AuthenticationPrincipal ParishUserDetails me, Model m) {
        boolean bap = !"confirmations".equals(tab);
        m.addAttribute("tab", bap ? "baptisms" : "confirmations");
        m.addAttribute("q", q);
        m.addAttribute("baptisms", bap ? records.baptisms(q, me) : null);
        m.addAttribute("confirmations", bap ? null : records.confirmations(q, me));
        m.addAttribute("canRecord", perms.canRecord(me));
        return "records/index";
    }

    // ---------------- baptisms ----------------
    @GetMapping("/baptisms/new")
    String newBaptism(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        return baptismView(null, new BaptismForm(), me, m);
    }

    @PostMapping("/baptisms")
    String createBaptism(@Valid @ModelAttribute("form") BaptismForm form, BindingResult br,
                         @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveBaptism(null, form, br, me, m, ra);
    }

    @GetMapping("/baptisms/{id:\\d+}")
    String editBaptism(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        return baptismView(id, records.baptismForm(id, me), me, m);
    }

    @PostMapping("/baptisms/{id:\\d+}")
    String updateBaptism(@PathVariable Integer id, @Valid @ModelAttribute("form") BaptismForm form, BindingResult br,
                         @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveBaptism(id, form, br, me, m, ra);
    }

    @PostMapping("/baptisms/{id:\\d+}/delete")
    String deleteBaptism(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            records.deleteBaptism(id, me);
            ra.addFlashAttribute("ok", "Baptism record deleted.");
            return "redirect:/records";
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/records/baptisms/" + id;
        }
    }

    @PostMapping("/baptisms/{id:\\d+}/certificate")
    String baptismCertificate(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return makeCertificate(CertificateType.BAPTISM, id, "/records/baptisms/" + id, me, ra);
    }

    // ---------------- confirmations ----------------
    @GetMapping("/confirmations/new")
    String newConfirmation(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        return confirmationView(null, new ConfirmationForm(), me, m);
    }

    @PostMapping("/confirmations")
    String createConfirmation(@Valid @ModelAttribute("form") ConfirmationForm form, BindingResult br,
                              @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveConfirmation(null, form, br, me, m, ra);
    }

    @GetMapping("/confirmations/{id:\\d+}")
    String editConfirmation(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        return confirmationView(id, records.confirmationForm(id, me), me, m);
    }

    @PostMapping("/confirmations/{id:\\d+}")
    String updateConfirmation(@PathVariable Integer id, @Valid @ModelAttribute("form") ConfirmationForm form, BindingResult br,
                              @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        return saveConfirmation(id, form, br, me, m, ra);
    }

    @PostMapping("/confirmations/{id:\\d+}/delete")
    String deleteConfirmation(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            records.deleteConfirmation(id, me);
            ra.addFlashAttribute("ok", "Confirmation record deleted.");
            return "redirect:/records?tab=confirmations";
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/records/confirmations/" + id;
        }
    }

    @PostMapping("/confirmations/{id:\\d+}/certificate")
    String confirmationCertificate(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return makeCertificate(CertificateType.CONFIRMATION, id, "/records/confirmations/" + id, me, ra);
    }

    // ------------------------------------------------------------------

    private String makeCertificate(CertificateType type, Integer id, String back, ParishUserDetails me, RedirectAttributes ra) {
        try {
            Integer certId = certificates.create(type, id, me);
            ra.addFlashAttribute("ok", "Certificate created. It now waits for the Vicar to authorise it.");
            return "redirect:/certificates/" + certId;
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:" + back;
        }
    }

    private String saveBaptism(Integer id, BaptismForm form, BindingResult br, ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                Integer saved = records.saveBaptism(id, form, me);
                ra.addFlashAttribute("ok", "Baptism record saved.");
                return "redirect:/records/baptisms/" + saved;
            } catch (ServiceException e) {
                br.reject("record", e.getMessage());
            }
        }
        return baptismView(id, form, me, m);
    }

    private String saveConfirmation(Integer id, ConfirmationForm form, BindingResult br, ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                Integer saved = records.saveConfirmation(id, form, me);
                ra.addFlashAttribute("ok", "Confirmation record saved.");
                return "redirect:/records/confirmations/" + saved;
            } catch (ServiceException e) {
                br.reject("record", e.getMessage());
            }
        }
        return confirmationView(id, form, me, m);
    }

    private String baptismView(Integer id, BaptismForm f, ParishUserDetails me, Model m) {
        m.addAttribute("id", id);
        m.addAttribute("form", f);
        m.addAttribute("canRecord", perms.canRecord(me));
        m.addAttribute("hasCertificate", id != null && records.baptismHasCertificate(id));
        return "records/baptism";
    }

    private String confirmationView(Integer id, ConfirmationForm f, ParishUserDetails me, Model m) {
        m.addAttribute("id", id);
        m.addAttribute("form", f);
        m.addAttribute("canRecord", perms.canRecord(me));
        m.addAttribute("hasCertificate", id != null && records.confirmationHasCertificate(id));
        m.addAttribute("baptisms", records.baptisms(null, me));
        return "records/confirmation";
    }
}
