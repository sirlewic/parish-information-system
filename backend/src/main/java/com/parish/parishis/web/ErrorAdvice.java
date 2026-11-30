package com.parish.parishis.web;

import com.parish.parishis.service.AccountException;
import com.parish.parishis.service.ServiceException;
import com.parish.parishis.storage.StorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.NoSuchElementException;

/**
 * Turns the errors a controller does not catch itself into a friendly page instead of a server error.
 * <p>
 * There is deliberately no catch-all handler for Exception: it would also swallow Spring's own 404, 400 and 405
 * responses and the 403 that Spring Security raises, and those already have the right pages.
 */
@Slf4j
@ControllerAdvice
class ErrorAdvice {

    @ExceptionHandler(NoSuchElementException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    String notFound(Model m) {
        return show(m, "That page does not exist", "It may have been removed, or the link may be wrong.");
    }

    /** A rule of the system was broken. The message was written to be read by the user. */
    @ExceptionHandler({ServiceException.class, StorageException.class, AccountException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    String rejected(RuntimeException e, Model m) {
        return show(m, "That could not be done", e.getMessage());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseStatus(HttpStatus.PAYLOAD_TOO_LARGE)
    String tooLarge(Model m) {
        return show(m, "That file is too large", "Files can be at most 5 MB. Compress or rescan the file and try again.");
    }

    /** Two people saved the same thing at once, or a rule in the database refused the data. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    String conflict(DataIntegrityViolationException e, Model m) {
        log.warn("Data integrity violation: {}", e.getMostSpecificCause().getMessage());
        return show(m, "That conflicts with something already saved",
                "Someone may have saved the same thing a moment ago. Go back, refresh the page and try again.");
    }

    private static String show(Model m, String title, String message) {
        m.addAttribute("errorTitle", title);
        m.addAttribute("errorMessage", message);
        return "error";
    }
}
