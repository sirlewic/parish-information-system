package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** Title and hymn number only. The system never stores lyrics. */
@Data
public class SongForm {
    @NotBlank(message = "Enter the song title.") @Size(max = 150)
    private String songTitle;

    @Size(max = 20)
    private String hymnNumber;

    @NotBlank(message = "Choose or type where it is sung.") @Size(max = 50)
    private String serviceSlot;
}
