package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.*;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Append-only. Setters exist only for the AuditService, which is the single writer;
 * the repository exposes no update or delete.
 */
@Entity
@Table(name = "audit_log")
@Getter
@Setter(AccessLevel.PACKAGE)
@NoArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Integer id;

    @Column(name = "user_id")
    private Integer userId;

    @Column(name = "affected_user_id")
    private Integer affectedUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "module", nullable = false, columnDefinition = "enum")
    private AuditModule module;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, columnDefinition = "enum")
    private AuditAction action;

    @Column(name = "table_name", length = 50)
    private String tableName;

    @Column(name = "record_id")
    private Integer recordId;

    /** JSON text. Mapped as plain String; MySQL parses it into its json type on insert. */
    @Column(name = "old_value", columnDefinition = "json")
    private String oldValue;

    @Column(name = "new_value", columnDefinition = "json")
    private String newValue;

    @Column(name = "description")
    private String description;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static AuditLog of(Integer userId, Integer affectedUserId, AuditModule module, AuditAction action,
                              String tableName, Integer recordId, String oldJson, String newJson,
                              String description, String ip) {
        AuditLog a = new AuditLog();
        a.userId = userId;
        a.affectedUserId = affectedUserId;
        a.module = module;
        a.action = action;
        a.tableName = tableName;
        a.recordId = recordId;
        a.oldValue = oldJson;
        a.newValue = newJson;
        a.description = description;
        a.ipAddress = ip;
        return a;
    }
}
