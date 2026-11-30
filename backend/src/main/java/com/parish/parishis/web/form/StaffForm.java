package com.parish.parishis.web.form;

import com.parish.parishis.domain.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StaffForm {
    @NotBlank(message = "Enter the full name.") @Size(max = 100)
    private String fullName;

    @NotBlank(message = "Enter the email.") @Email(message = "Enter a valid email.") @Size(max = 100)
    private String email;

    @Size(max = 20)
    private String phone;

    @NotNull(message = "Choose a role.")
    private Role role;
}
