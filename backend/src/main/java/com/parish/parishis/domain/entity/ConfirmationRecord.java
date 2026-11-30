package com.parish.parishis.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "confirmation_records")
@Getter
@Setter
@NoArgsConstructor
public class ConfirmationRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "confirmation_id")
    private Integer id;

    @Column(name = "register_no", nullable = false, length = 30)
    private String registerNo;

    /** Set when the candidate was baptised in this parish and has a baptism record here. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "baptism_id")
    private BaptismRecord baptism;

    @Column(name = "baptism_date")
    private LocalDate baptismDate;

    @Column(name = "baptism_parish", length = 120)
    private String baptismParish;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "confirmation_date", nullable = false)
    private LocalDate confirmationDate;

    @Column(name = "officiating_bishop", nullable = false, length = 100)
    private String officiatingBishop;

    @Column(name = "recorded_by", nullable = false)
    private Integer recordedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
