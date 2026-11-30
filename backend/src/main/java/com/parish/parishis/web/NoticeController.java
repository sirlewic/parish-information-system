package com.parish.parishis.web;

import com.parish.parishis.domain.entity.Notice;
import com.parish.parishis.security.ParishUserDetails;
import com.parish.parishis.service.NoticeService;
import com.parish.parishis.storage.FileStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;

/**
 * What a visitor or member sees: the notice board and the notice pictures.
 */
@Controller
@RequiredArgsConstructor
class NoticeController {

    private final NoticeService notices;
    private final FileStorageService files;

    @GetMapping("/notices")
    String board(@AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("notices", notices.activeFor(me));
        m.addAttribute("canDownload", notices.canDownload(me));
        return "notices/board";
    }

    /**
     * The picture of one notice. 404 unless this viewer may see the notice today.
     */
    @GetMapping("/files/notices/{id:\\d+}")
    ResponseEntity<Resource> picture(@PathVariable Integer id, @RequestParam(defaultValue = "false") boolean download,
                                     @AuthenticationPrincipal ParishUserDetails me) {
        Notice n = notices.viewable(id, me);
        if (n.getImagePath() == null) {
            return ResponseEntity.notFound().build();
        }
        Resource r = files.load(n.getImagePath());
        MediaType type = n.getImagePath().endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        ResponseEntity.BodyBuilder ok = ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePrivate());
        if (download && notices.canDownload(me)) {
            notices.logDownload(n, me);
            String name = n.getImageOriginalName() != null ? n.getImageOriginalName() : "notice-" + n.getId();
            ok.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString());
        }
        return ok.body(r);
    }

    /**
     * All notices this person can see today, as plain text for the projection slides.
     */
    @GetMapping("/notices/download.txt")
    ResponseEntity<byte[]> text(@AuthenticationPrincipal ParishUserDetails me) {
        if (!notices.canDownload(me)) {
            throw new AccessDeniedException("Not allowed to download notices");
        }
        StringBuilder sb = new StringBuilder();
        for (Notice n : notices.activeFor(me)) {
            sb.append(n.getTitle()).append('\n');
            if (n.getBody() != null) {
                sb.append(n.getBody()).append('\n');
            }
            sb.append("(until ").append(n.getEndDate()).append(")\n\n");
        }
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"notices-" + LocalDate.now() + ".txt\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }
}
