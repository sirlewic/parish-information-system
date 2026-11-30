package com.parish.parishis.web;

import com.parish.parishis.domain.entity.CertificateDocument;
import com.parish.parishis.domain.entity.CertificateTemplate;
import com.parish.parishis.domain.enums.CertificateStatus;
import com.parish.parishis.domain.enums.CertificateType;
import com.parish.parishis.domain.enums.FileType;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.*;
import com.parish.parishis.storage.FileStorageService;
import com.parish.parishis.storage.StorageException;
import com.parish.parishis.web.form.PeriodForm;
import com.parish.parishis.web.form.TemplateUploadForm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Certificates, their templates and issuance periods. The rules live in the services; who may act is in CertificatePermissions. */
@Controller
@RequestMapping("/certificates")
@RequiredArgsConstructor
class CertificateController {

    private final CertificateService certificates;
    private final CertificateTemplateService templates;
    private final IssuancePeriodService periods;
    private final CertificatePermissions perms;
    private final FileStorageService storage;

    // ---------------------------------------------------------------- certificates

    @GetMapping
    String list(@RequestParam(required = false) CertificateStatus status, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("rows", certificates.list(status, me));
        m.addAttribute("status", status);
        m.addAttribute("statuses", CertificateStatus.values());
        return "certificates/list";
    }

    @GetMapping("/{id:\\d+}")
    String detail(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        CertificateService.Detail d = certificates.detail(id, me);
        m.addAttribute("d", d);
        m.addAttribute("canAuthorise", perms.canAuthorise(me));
        m.addAttribute("canHandle", perms.canHandle(me));
        return "certificates/detail";
    }

    @PostMapping("/{id:\\d+}/authorise")
    String authorise(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return step(id, ra, () -> {
            certificates.authorise(id, me);
            ra.addFlashAttribute("ok", "Authorised. It can now be printed.");
        });
    }

    /** Counts the print, then shows the preview page. The PDF itself is served by pdf(), which changes nothing, so a reload never counts twice. */
    @PostMapping("/{id:\\d+}/print")
    String print(@PathVariable Integer id, @RequestParam(defaultValue = "template") String mode,
                 @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            certificates.markPrinted(id, me);
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
            return "redirect:/certificates/" + id;
        }
        return "redirect:/certificates/" + id + "/print?mode=" + ("text".equals(mode) ? "text" : "template");
    }

    /** A normal page (with the site icon and a toolbar) that holds the PDF. */
    @GetMapping("/{id:\\d+}/print")
    String printPage(@PathVariable Integer id, @RequestParam(defaultValue = "template") String mode,
                     @AuthenticationPrincipal ParishUserDetails me, Model m) {
        CertificateService.Detail d = certificates.detail(id, me);
        m.addAttribute("d", d);
        m.addAttribute("mode", "text".equals(mode) ? "text" : "template");
        return "certificates/print";
    }

    @GetMapping("/{id:\\d+}/print.pdf")
    ResponseEntity<byte[]> pdf(@PathVariable Integer id, @RequestParam(defaultValue = "template") String mode,
                               @AuthenticationPrincipal ParishUserDetails me) {
        byte[] pdf = certificates.pdf(id, !"text".equals(mode), me);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename("certificate-" + id + ".pdf").build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(pdf);
    }

    @PostMapping("/{id:\\d+}/final")
    String finalCopy(@PathVariable Integer id, @RequestParam MultipartFile file,
                     @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return step(id, ra, () -> {
            certificates.issue(id, file, me);
            ra.addFlashAttribute("ok", "Signed copy saved. The certificate is issued.");
        });
    }

    @PostMapping("/{id:\\d+}/supporting")
    String supporting(@PathVariable Integer id, @RequestParam MultipartFile file, @RequestParam(required = false) String description,
                      @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        return step(id, ra, () -> {
            certificates.addSupporting(id, description, file, me);
            ra.addFlashAttribute("ok", "Document saved.");
        });
    }

    @GetMapping("/documents/{docId:\\d+}/download")
    ResponseEntity<Resource> downloadDocument(@PathVariable Integer docId, @AuthenticationPrincipal ParishUserDetails me) {
        CertificateDocument d = certificates.document(docId, me);
        return file(storage.load(d.getFilePath()), d.getFileType(), d.getOriginalName());
    }

    // ---------------------------------------------------------------- templates

    @GetMapping("/templates")
    String templateList(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        return templateView(new TemplateUploadForm(), me, m);
    }

    @PostMapping("/templates")
    String templateUpload(@Valid @ModelAttribute("form") TemplateUploadForm form, BindingResult br,
                          @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                templates.upload(form.getTemplateName(), form.getCertificateType(), form.getVersion(), form.getFile(), me);
                ra.addFlashAttribute("ok", "Template uploaded. It waits for the Vicar's approval.");
                return "redirect:/certificates/templates";
            } catch (ServiceException | StorageException e) {
                br.reject("template", e.getMessage());
            }
        }
        return templateView(form, me, m);
    }

    @PostMapping("/templates/{id:\\d+}/approve")
    String templateApprove(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            templates.approve(id, me);
            ra.addFlashAttribute("ok", "Template approved.");
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/certificates/templates";
    }

    @PostMapping("/templates/{id:\\d+}/retire")
    String templateRetire(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            templates.retire(id, me);
            ra.addFlashAttribute("ok", "Template retired.");
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/certificates/templates";
    }

    @GetMapping("/templates/{id:\\d+}/download")
    ResponseEntity<Resource> templateDownload(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me) {
        CertificateTemplate t = templates.get(id, me);
        return file(templates.file(t), t.getFileType(), t.getOriginalName());
    }

    // ---------------------------------------------------------------- periods

    @GetMapping("/periods")
    String periodList(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        PeriodForm f = new PeriodForm();
        f.setStartDate(LocalDate.now());
        f.setEndDate(LocalDate.now().plusDays(6));
        return periodView(f, me, m);
    }

    @PostMapping("/periods")
    String periodOpen(@Valid @ModelAttribute("form") PeriodForm form, BindingResult br,
                      @AuthenticationPrincipal ParishUserDetails me, Model m, RedirectAttributes ra) {
        if (!br.hasErrors()) {
            try {
                periods.open(form, me);
                ra.addFlashAttribute("ok", "Period opened.");
                return "redirect:/certificates/periods";
            } catch (ServiceException e) {
                br.reject("period", e.getMessage());
            }
        }
        return periodView(form, me, m);
    }

    @PostMapping("/periods/{id:\\d+}/template")
    String periodTemplate(@PathVariable Integer id, @RequestParam(required = false) Integer templateId,
                          @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            periods.changeTemplate(id, templateId, me);
            ra.addFlashAttribute("ok", "Template changed for this period.");
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/certificates/periods";
    }

    @PostMapping("/periods/{id:\\d+}/close")
    String periodClose(@PathVariable Integer id, @AuthenticationPrincipal ParishUserDetails me, RedirectAttributes ra) {
        try {
            periods.closeToday(id, me);
            ra.addFlashAttribute("ok", "Period closed as of today.");
        } catch (ServiceException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/certificates/periods";
    }

    // ------------------------------------------------------------------

    private String templateView(TemplateUploadForm f, ParishUserDetails me, Model m) {
        m.addAttribute("form", f);
        m.addAttribute("templates", templates.all(me));
        m.addAttribute("canRecord", perms.canRecord(me));
        m.addAttribute("canAuthorise", perms.canAuthorise(me));
        m.addAttribute("types", CertificateType.values());
        return "certificates/templates";
    }

    private String periodView(PeriodForm f, ParishUserDetails me, Model m) {
        m.addAttribute("form", f);
        m.addAttribute("periods", periods.all(me));
        m.addAttribute("today", LocalDate.now());
        m.addAttribute("maxChanges", IssuancePeriodService.MAX_TEMPLATE_CHANGES);
        m.addAttribute("canRecord", perms.canRecord(me));
        m.addAttribute("types", CertificateType.values());
        List<CertificateTemplate> usable = new ArrayList<>(templates.approved(CertificateType.BAPTISM, me));
        usable.addAll(templates.approved(CertificateType.CONFIRMATION, me));
        m.addAttribute("usable", usable);
        return "certificates/periods";
    }

    private String step(Integer id, RedirectAttributes ra, Runnable action) {
        try {
            action.run();
        } catch (ServiceException | StorageException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/certificates/" + id;
    }

    private static ResponseEntity<Resource> file(Resource r, FileType type, String name) {
        MediaType mt = switch (type) {
            case PDF -> MediaType.APPLICATION_PDF;
            case PNG -> MediaType.IMAGE_PNG;
            case JPG -> MediaType.IMAGE_JPEG;
        };
        return ResponseEntity.ok().contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(name).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(r);
    }
}
