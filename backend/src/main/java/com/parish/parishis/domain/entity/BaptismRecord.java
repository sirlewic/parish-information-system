package com.parish.parishis.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "baptism_records")
@Getter
@Setter
@NoArgsConstructor
public class BaptismRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "baptism_id")
    private Integer id;

    @Column(name = "register_no", nullable = false, length = 30)
    private String registerNo;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "baptism_date", nullable = false)
    private LocalDate baptismDate;

    @Column(name = "father_name", length = 100)
    private String fatherName;

    @Column(name = "mother_name", length = 100)
    private String motherName;

    @Column(name = "officiating_minister", nullable = false, length = 100)
    private String officiatingMinister;

    @Column(name = "recorded_by", nullable = false)
    private Integer recordedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
