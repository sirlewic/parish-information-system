package com.parish.parishis.web;

import com.parish.parishis.audit.AuditQueryService;
import com.parish.parishis.security.ParishUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequiredArgsConstructor
class AuditController {

    private final AuditQueryService audit;

    @GetMapping("/audit")
    String list(@RequestParam(defaultValue = "0") int page, @AuthenticationPrincipal ParishUserDetails me, Model m) {
        m.addAttribute("page", audit.visibleTo(me, page, 25));
        return "audit/list";
    }
}
