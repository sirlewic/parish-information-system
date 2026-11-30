package com.parish.parishis.web.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ForgotForm {
    @NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email.")
    private String email;
}
