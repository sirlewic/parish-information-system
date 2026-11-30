package com.parish.parishis.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "scripture_readings")
@Getter
@Setter
@NoArgsConstructor
public class ScriptureReading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reading_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private Service service;

    @Column(name = "reading_label", nullable = false, length = 30)
    private String readingLabel;

    @Column(name = "book_reference", nullable = false, length = 100)
    private String bookReference;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;
}
