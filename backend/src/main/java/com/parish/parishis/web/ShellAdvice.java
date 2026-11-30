package com.parish.parishis.web;

import com.parish.parishis.security.ParishUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Makes the signed-in user available to every page as ${me} (null when signed out). */
@ControllerAdvice
class ShellAdvice {
    @ModelAttribute("me")
    ParishUserDetails me(@AuthenticationPrincipal ParishUserDetails me) {
        return me;
    }
}
