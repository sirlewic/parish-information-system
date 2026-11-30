package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "sermon_suggestions")
@Getter
@Setter
@NoArgsConstructor
public class SermonSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "suggestion_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sermon_id", nullable = false)
    private Sermon sermon;

    @Column(name = "user_id", nullable = false)
    private Integer userId;

    @Column(name = "suggestion_text", nullable = false, columnDefinition = "text")
    private String suggestionText;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "enum")
    private SuggestionStatus status = SuggestionStatus.PENDING;

    @Column(name = "reviewed_by")
    private Integer reviewedBy;

    @CreationTimestamp
    @Column(name = "submitted_at", nullable = false, updatable = false)
    private LocalDateTime submittedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;
}
