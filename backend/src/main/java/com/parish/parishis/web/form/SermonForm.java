package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SermonForm {
    @NotBlank(message = "Enter the sermon title.") @Size(max = 150, message = "Keep the title under 150 characters.")
    private String sermonTitle;

    @Size(max = 100)
    private String preacher;

    @Size(max = 20000, message = "Keep the notes under 20,000 characters.")
    private String notes;
}
