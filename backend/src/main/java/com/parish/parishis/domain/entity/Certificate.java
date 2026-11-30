package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "certificates")
@Getter
@Setter
@NoArgsConstructor
public class Certificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "certificate_id")
    private Integer id;

    @Column(name = "certificate_no", nullable = false, length = 30)
    private String certificateNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "certificate_type", nullable = false, columnDefinition = "enum")
    private CertificateType certificateType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private IssuancePeriod period;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "baptism_id")
    private BaptismRecord baptism;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmation_id")
    private ConfirmationRecord confirmation;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "enum")
    private CertificateStatus status = CertificateStatus.PENDING;

    @Column(name = "authorised_by")
    private Integer authorisedBy;

    @Column(name = "authorised_at")
    private LocalDateTime authorisedAt;

    @Column(name = "printed_by")
    private Integer printedBy;

    @Column(name = "printed_at")
    private LocalDateTime printedAt;

    @Column(name = "print_count", nullable = false)
    private int printCount;

    @Column(name = "issued_at")
    private LocalDateTime issuedAt;
}
