package com.parish.parishis.web.form;

import com.parish.parishis.domain.enums.NoticeVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;

@Data
public class NoticeForm {
    @NotBlank(message = "Enter a title.") @Size(max = 150, message = "Keep the title under 150 characters.")
    private String title;

    @Size(max = 5000, message = "Keep the text under 5,000 characters.")
    private String body;

    @NotNull(message = "Choose who can see this notice.")
    private NoticeVisibility visibility = NoticeVisibility.PUBLIC;

    @NotNull(message = "Choose the first day.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @NotNull(message = "Choose the last day.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    /** Optional. JPG or PNG; landscape works best. */
    private MultipartFile image;

    /** Edit screen only: tick to take the current picture off. */
    private boolean removeImage;
}
