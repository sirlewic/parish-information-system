package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
public class BaptismForm {
    @NotBlank(message = "Enter the register number.") @Size(max = 30, message = "Keep it under 30 characters.")
    private String registerNo;
    @NotBlank(message = "Enter the full name.") @Size(max = 120, message = "Keep it under 120 characters.")
    private String fullName;
    @NotNull(message = "Enter the date of birth.") @PastOrPresent(message = "The date of birth cannot be in the future.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;
    @NotNull(message = "Enter the baptism date.") @PastOrPresent(message = "The baptism date cannot be in the future.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate baptismDate;
    @Size(max = 100, message = "Keep it under 100 characters.")
    private String fatherName;
    @Size(max = 100, message = "Keep it under 100 characters.")
    private String motherName;
    @NotBlank(message = "Enter the officiating minister.") @Size(max = 100, message = "Keep it under 100 characters.")
    private String officiatingMinister;

    /** Always four rows on the page; blank rows are ignored. */
    private List<SponsorRow> sponsors = new ArrayList<>(List.of(new SponsorRow(), new SponsorRow(), new SponsorRow(), new SponsorRow()));

    @Data
    public static class SponsorRow {
        @Size(max = 120, message = "Keep it under 120 characters.")
        private String fullName;
        /** GODPARENT or ADULT_SPONSOR */
        private String role = "GODPARENT";
        /** The Secretary ticks this once eligibility to act as a godparent is confirmed. */
        private boolean eligibilityConfirmed;
    }
}
