package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReadingForm {
    @NotBlank(message = "Choose or type a label.") @Size(max = 30)
    private String readingLabel;

    @NotBlank(message = "Enter the passage, e.g. Isaiah 40:1-11.") @Size(max = 100)
    private String bookReference;
}
