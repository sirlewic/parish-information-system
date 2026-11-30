package com.parish.parishis.web.form;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** One song line on the new-service page. A blank title means "skip this one". */
@Data
public class SongRow {
    @Size(max = 50)
    private String slot;

    @Size(max = 150, message = "A song title must be under 150 characters.")
    private String title;

    @Size(max = 20, message = "A hymn number must be under 20 characters.")
    private String hymn;
}
