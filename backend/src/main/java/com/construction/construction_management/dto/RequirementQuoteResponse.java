package com.construction.construction_management.dto;

import com.construction.construction_management.entity.RequirementQuote;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
public class RequirementQuoteResponse {
    int id;
    ProjectRequirementResponse requirement;
    ContractorDirectoryResponse contractor;
    String status;
    BigDecimal amount;
    Integer durationDays;
    String message;
    String responseNote;
    LocalDateTime createdAt;
    LocalDateTime respondedAt;

    public static RequirementQuoteResponse from(RequirementQuote quote,
                                                ProjectRequirementResponse requirement,
                                                ContractorDirectoryResponse contractor) {
        return new RequirementQuoteResponse(
                quote.getId(),
                requirement,
                contractor,
                quote.getStatus().name(),
                quote.getAmount(),
                quote.getDurationDays(),
                quote.getMessage(),
                quote.getResponseNote(),
                quote.getCreatedAt(),
                quote.getRespondedAt()
        );
    }
}
