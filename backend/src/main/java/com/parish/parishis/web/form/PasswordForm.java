package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** Used by "change password" (current is required) and by the emailed-link page (current is unused). */
@Data
public class PasswordForm {
    private String current;

    @NotBlank(message = "Choose a new password.")
    private String password;

    @NotBlank(message = "Type the new password again.")
    private String confirm;

    private String token;
}
