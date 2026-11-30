package com.parish.parishis.web.form;

import com.parish.parishis.domain.enums.CertificateType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Data
public class TemplateUploadForm {
    @NotBlank(message = "Enter a name.") @Size(max = 100, message = "Keep the name under 100 characters.")
    private String templateName;
    @NotNull(message = "Choose the certificate type.")
    private CertificateType certificateType = CertificateType.BAPTISM;
    @NotBlank(message = "Enter a version, e.g. 1.0.") @Size(max = 10, message = "Keep the version under 10 characters.")
    private String version = "1.0";
    private MultipartFile file;
}
