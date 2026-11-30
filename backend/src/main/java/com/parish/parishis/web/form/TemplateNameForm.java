package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class TemplateNameForm {
    @NotBlank(message = "Give the template a name.") @Size(max = 100, message = "Keep the name under 100 characters.")
    private String name;
}
