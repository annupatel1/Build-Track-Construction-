package com.construction.construction_management.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.Setter;

/** An owner's request for a quote from a contractor against one posted requirement. */
@Getter
@Setter
@Entity
@Table(name = "requirement_quote", uniqueConstraints = @UniqueConstraint(
        name = "uk_requirement_quote_contractor",
        columnNames = {"requirement_id", "contractor_id"}))
public class RequirementQuote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    int id;

    @ManyToOne(optional = false)
    ProjectRequirement requirement;

    @ManyToOne(optional = false)
    User contractor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    RequirementQuoteStatus status = RequirementQuoteStatus.REQUESTED;

    @Column(precision = 14, scale = 2)
    BigDecimal amount;

    Integer durationDays;

    @Column(length = 1000)
    String message;

    @Column(length = 1000)
    String responseNote;

    @Column(nullable = false)
    LocalDateTime createdAt;

    LocalDateTime respondedAt;
}
