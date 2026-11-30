package com.parish.parishis.web.form;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class SpendingForm {
    @NotNull(message = "Choose a category.")
    private Integer categoryId;

    @NotNull(message = "Choose the date.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate spendDate;

    @Size(max = 255, message = "Keep the description under 255 characters.")
    private String description;

    @NotNull(message = "Enter the amount.")
    @DecimalMin(value = "0.01", message = "The amount must be more than zero.")
    @Digits(integer = 10, fraction = 2, message = "Use at most two decimal places.")
    private BigDecimal amount;

    @Size(max = 100, message = "Keep the payee under 100 characters.")
    private String payee;

    @Size(max = 50, message = "Keep the voucher number under 50 characters.")
    private String voucherRef;
}
