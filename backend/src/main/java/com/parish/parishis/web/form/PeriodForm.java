package com.parish.parishis.web.form;

import com.parish.parishis.domain.enums.CertificateType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
public class PeriodForm {
    @NotBlank(message = "Enter a name, e.g. Baptism certificates, November 2026.") @Size(max = 100, message = "Keep the name under 100 characters.")
    private String periodName;
    @NotNull(message = "Choose the certificate type.")
    private CertificateType certificateType = CertificateType.BAPTISM;
    @NotNull(message = "Choose a template.")
    private Integer templateId;
    @NotNull(message = "Choose the first day.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;
    @NotNull(message = "Choose the last day.") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
