package com.parish.parishis.web.form;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Data
public class ServiceForm {
    @NotNull(message = "Choose the date.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate serviceDate;

    @NotNull(message = "Enter the start time.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime startTime;

    @NotBlank(message = "Choose or type the kind of service.") @Size(max = 50)
    private String serviceType;

    @NotBlank(message = "Enter a title.") @Size(max = 150, message = "Keep the title under 150 characters.")
    private String title;

    /** Name in the church calendar, e.g. "Third Sunday of Advent". */
    @Size(max = 100)
    private String liturgicalName;

    /** Collect of the day (sala ya siku). */
    @Size(max = 4000, message = "Keep the collect under 4000 characters.")
    private String collectOfDay;

    /** Filled only when a service is started from a template: one row per reading and song slot. */
    @Valid
    private List<ReadingRow> readingRows = new ArrayList<>();

    @Valid
    private List<SongRow> songRows = new ArrayList<>();
}
