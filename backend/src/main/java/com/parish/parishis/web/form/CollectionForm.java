package com.parish.parishis.web.form;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One weekly total. There is deliberately no field for who gave: per-person giving is never recorded. */
@Data
public class CollectionForm {
    @NotNull(message = "Choose the Sunday (or first day) of the week.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate weekStartDate;

    @NotNull(message = "Enter the total collected.")
    @DecimalMin(value = "0.01", message = "The total must be more than zero.")
    @Digits(integer = 10, fraction = 2, message = "Use at most two decimal places.")
    private BigDecimal totalAmount;

    @Size(max = 255, message = "Keep the note under 255 characters.")
    private String notes;
}
