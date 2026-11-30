package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "sacrament_sponsors")
@Getter
@Setter
@NoArgsConstructor
public class SacramentSponsor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sponsor_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "baptism_id", nullable = false)
    private BaptismRecord baptism;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, columnDefinition = "enum")
    private SponsorRole role;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(name = "eligibility_confirmed", nullable = false)
    private boolean eligibilityConfirmed;
}
