package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** One personal note. The service is optional: a note can be about a particular service or about nothing in particular. */
@Data
public class NoteForm {

    @NotBlank(message = "Write something in the note.")
    @Size(max = 5000, message = "A note can be at most 5000 characters.")
    private String noteText;

    private Integer serviceId;
}
