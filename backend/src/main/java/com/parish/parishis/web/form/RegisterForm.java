package com.parish.parishis.web.form;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterForm {
    @NotBlank(message = "Enter your full name.") @Size(max = 100, message = "Keep it under 100 characters.")
    private String fullName;

    @NotBlank(message = "Enter your email.") @Email(message = "Enter a valid email.") @Size(max = 100)
    private String email;

    @Size(max = 20, message = "Keep it under 20 characters.")
    private String phone;

    @NotBlank(message = "Choose a password.")
    private String password;

    @NotBlank(message = "Type the password again.")
    private String confirm;
}
