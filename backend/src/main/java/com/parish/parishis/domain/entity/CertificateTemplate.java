package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "certificate_templates")
@Getter
@Setter
@NoArgsConstructor
public class CertificateTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "template_id")
    private Integer id;

    @Column(name = "template_name", nullable = false, length = 100)
    private String templateName;

    @Enumerated(EnumType.STRING)
    @Column(name = "certificate_type", nullable = false, columnDefinition = "enum")
    private CertificateType certificateType;

    @Column(name = "version", nullable = false, length = 10)
    private String version;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "enum")
    private TemplateStatus status = TemplateStatus.PENDING;

    @Column(name = "file_path", nullable = false)
    private String filePath;

    @Column(name = "original_name", nullable = false, length = 150)
    private String originalName;

    @Enumerated(EnumType.STRING)
    @Column(name = "file_type", nullable = false, columnDefinition = "enum")
    private FileType fileType;

    @Column(name = "file_size", nullable = false)
    private Integer fileSize;

    @Column(name = "sha256", nullable = false, columnDefinition = "char(64)")
    private String sha256;

    @Column(name = "uploaded_by", nullable = false)
    private Integer uploadedBy;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    @Column(name = "approved_by")
    private Integer approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;
}
