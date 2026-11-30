package com.parish.parishis.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "service_songs")
@Getter
@Setter
@NoArgsConstructor
public class ServiceSong {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "song_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private Service service;

    @Column(name = "song_title", nullable = false, length = 150)
    private String songTitle;

    @Column(name = "hymn_number", length = 20)
    private String hymnNumber;

    @Column(name = "service_slot", nullable = false, length = 50)
    private String serviceSlot;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;

    @Column(name = "entered_by", nullable = false)
    private Integer enteredBy;
}
