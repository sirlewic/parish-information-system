package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "issuance_periods")
@Getter
@Setter
@NoArgsConstructor
public class IssuancePeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "period_id")
    private Integer id;

    @Column(name = "period_name", nullable = false, length = 100)
    private String periodName;

    @Enumerated(EnumType.STRING)
    @Column(name = "certificate_type", nullable = false, columnDefinition = "enum")
    private CertificateType certificateType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private CertificateTemplate template;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "opened_by", nullable = false)
    private Integer openedBy;

    /** How many times the template was swapped. IssuancePeriodService.MAX_TEMPLATE_CHANGES is the limit. */
    @Column(name = "template_changes", nullable = false)
    private int templateChanges;
}
