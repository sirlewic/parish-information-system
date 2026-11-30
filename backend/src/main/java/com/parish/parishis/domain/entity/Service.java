package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "services")
@Getter
@Setter
@NoArgsConstructor
public class Service {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "service_id")
    private Integer id;

    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "service_type", nullable = false, length = 50)
    private String serviceType;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "liturgical_name", length = 100)
    private String liturgicalName;

    @Column(name = "collect_of_day", columnDefinition = "text")
    private String collectOfDay;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "enum")
    private ServiceStatus status = ServiceStatus.DRAFT;

    /**
     * While this is in the future the service is editable even though its 7 days have passed (Vicar reopened it).
     */
    @Column(name = "reopened_until")
    private LocalDateTime reopenedUntil;

    @Column(name = "run_sheet_taken_at")
    private LocalDateTime runSheetTakenAt;

    @Column(name = "run_sheet_taken_by")
    private Integer runSheetTakenBy;

    @Column(name = "created_by", nullable = false)
    private Integer createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
