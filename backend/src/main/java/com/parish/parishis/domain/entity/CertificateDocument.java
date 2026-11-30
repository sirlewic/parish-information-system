package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "certificate_documents")
@Getter
@Setter
@NoArgsConstructor
public class CertificateDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "document_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "certificate_id", nullable = false)
    private Certificate certificate;

    @Enumerated(EnumType.STRING)
    @Column(name = "doc_type", nullable = false, columnDefinition = "enum")
    private DocType docType;

    @Column(name = "description")
    private String description;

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

    @Column(name = "version_no", nullable = false)
    private int versionNo;

    @Column(name = "uploaded_by", nullable = false)
    private Integer uploadedBy;

    @CreationTimestamp
    @Column(name = "uploaded_at", nullable = false, updatable = false)
    private LocalDateTime uploadedAt;
}
