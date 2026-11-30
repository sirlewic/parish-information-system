package com.parish.parishis.web.form;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
public class ConfirmationForm {
    @NotBlank(message = "Enter the register number.") @Size(max = 30, message = "Keep it under 30 characters.")
    private String registerNo;
    @NotBlank(message = "Enter the full name.") @Size(max = 120, message = "Keep it under 120 characters.")
    private String fullName;
    @PastOrPresent(message = "The date of birth cannot be in the future.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateOfBirth;
    @NotNull(message = "Enter the confirmation date.") @PastOrPresent(message = "The confirmation date cannot be in the future.")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate confirmationDate;
    @NotBlank(message = "Enter the officiating bishop.") @Size(max = 100, message = "Keep it under 100 characters.")
    private String officiatingBishop;

    /** Optional: pick a baptism record of this parish. Leave empty if baptised elsewhere. */
    private Integer baptismId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate baptismDate;
    @Size(max = 120, message = "Keep it under 120 characters.")
    private String baptismParish;
}
