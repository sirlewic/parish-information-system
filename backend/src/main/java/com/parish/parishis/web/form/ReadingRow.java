package com.parish.parishis.web.form;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** One reading line on the new-service page. A blank passage means "skip this one". */
@Data
public class ReadingRow {
    @Size(max = 30)
    private String label;

    @Size(max = 100, message = "A passage must be under 100 characters.")
    private String passage;
}
