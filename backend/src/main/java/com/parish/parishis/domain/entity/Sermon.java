package com.parish.parishis.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "sermons")
@Getter
@Setter
@NoArgsConstructor
public class Sermon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sermon_id")
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "service_id", nullable = false)
    private Service service;

    @Column(name = "sermon_title", nullable = false, length = 150)
    private String sermonTitle;

    @Column(name = "preacher", length = 100)
    private String preacher;

    @Column(name = "notes", columnDefinition = "text")
    private String notes;

    @Column(name = "notes_added_by", nullable = false)
    private Integer notesAddedBy;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
