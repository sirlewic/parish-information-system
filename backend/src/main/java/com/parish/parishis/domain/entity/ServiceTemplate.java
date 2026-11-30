package com.parish.parishis.domain.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "service_templates")
@Getter
@Setter
@NoArgsConstructor
public class ServiceTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "template_id")
    private Integer id;

    @Column(name = "template_name", nullable = false, length = 100)
    private String templateName;

    @Column(name = "service_type", nullable = false, length = 50)
    private String serviceType;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "created_by", nullable = false)
    private Integer createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
