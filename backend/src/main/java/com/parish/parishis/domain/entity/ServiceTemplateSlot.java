package com.parish.parishis.domain.entity;

import com.parish.parishis.domain.enums.SlotKind;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "service_template_slots")
@Getter
@Setter
@NoArgsConstructor
public class ServiceTemplateSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "slot_id")
    private Integer id;

    @Column(name = "template_id", nullable = false)
    private Integer templateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "slot_kind", nullable = false, columnDefinition = "enum")
    private SlotKind slotKind;

    @Column(name = "slot_label", nullable = false, length = 50)
    private String slotLabel;

    @Column(name = "sequence_no", nullable = false)
    private int sequenceNo;
}
