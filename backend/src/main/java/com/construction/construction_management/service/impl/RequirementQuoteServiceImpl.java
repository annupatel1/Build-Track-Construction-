package com.construction.construction_management.service.impl;

import com.construction.construction_management.dto.ContractorDirectoryResponse;
import com.construction.construction_management.dto.DirectoryUserResponse;
import com.construction.construction_management.dto.ProjectRequirementResponse;
import com.construction.construction_management.dto.RequirementInviteRequest;
import com.construction.construction_management.dto.RequirementQuoteDeclineRequest;
import com.construction.construction_management.dto.RequirementQuoteRequest;
import com.construction.construction_management.dto.RequirementQuoteResponse;
import com.construction.construction_management.entity.AccountStatus;
import com.construction.construction_management.entity.NotificationType;
import com.construction.construction_management.entity.ProjectRequirement;
import com.construction.construction_management.entity.RequirementQuote;
import com.construction.construction_management.entity.RequirementQuoteStatus;
import com.construction.construction_management.entity.RequirementStatus;
import com.construction.construction_management.entity.RoleName;
import com.construction.construction_management.entity.User;
import com.construction.construction_management.exception.BadRequestException;
import com.construction.construction_management.exception.ResourceNotFoundException;
import com.construction.construction_management.repository.ProjectRequirementRepository;
import com.construction.construction_management.repository.RequirementQuoteRepository;
import com.construction.construction_management.repository.UserRepository;
import com.construction.construction_management.security.CurrentUser;
import com.construction.construction_management.service.AuditService;
import com.construction.construction_management.service.ContractorProfileService;
import com.construction.construction_management.service.NotificationService;
import com.construction.construction_management.service.RequirementQuoteService;
import com.construction.construction_management.util.Money;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class RequirementQuoteServiceImpl implements RequirementQuoteService {

    private final RequirementQuoteRepository quoteRepository;
    private final ProjectRequirementRepository requirementRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final NotificationService notificationService;
    private final ContractorProfileService contractorProfileService;

    public RequirementQuoteServiceImpl(RequirementQuoteRepository quoteRepository,
                                       ProjectRequirementRepository requirementRepository,
                                       UserRepository userRepository,
                                       CurrentUser currentUser,
                                       AuditService auditService,
                                       NotificationService notificationService,
                                       ContractorProfileService contractorProfileService) {
        this.quoteRepository = quoteRepository;
        this.requirementRepository = requirementRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.notificationService = notificationService;
        this.contractorProfileService = contractorProfileService;
    }

    @Override
    @Transactional
    public List<RequirementQuoteResponse> invite(int requirementId, RequirementInviteRequest request) {
        ProjectRequirement requirement = ownedRequirement(requirementId);
        if (requirement.getStatus() != RequirementStatus.OPEN) {
            throw new BadRequestException("This requirement is closed");
        }
        String message = clean(request.getMessage());
        Set<Integer> ids = new LinkedHashSet<>(request.getContractorIds());
        for (Integer contractorId : ids) {
            if (contractorId == null) {
                throw new BadRequestException("Choose valid contractors");
            }
            User contractor = userRepository.findById(contractorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Contractor not found"));
            if (contractor.getRole() == null || contractor.getRole().getName() != RoleName.CONTRACTOR
                    || contractor.getAccountStatus() != AccountStatus.ACTIVE) {
                throw new BadRequestException("Selected user is not an active contractor");
            }
            RequirementQuote quote = quoteRepository
                    .findByRequirementIdAndContractorId(requirementId, contractorId)
                    .orElse(null);
            boolean fresh = quote == null;
            if (quote == null) {
                quote = new RequirementQuote();
                quote.setRequirement(requirement);
                quote.setContractor(contractor);
            } else if (quote.getStatus() == RequirementQuoteStatus.REQUESTED
                    || quote.getStatus() == RequirementQuoteStatus.QUOTED) {
                continue;
            } else {
                fresh = true;
            }
            quote.setStatus(RequirementQuoteStatus.REQUESTED);
            quote.setAmount(null);
            quote.setDurationDays(null);
            quote.setMessage(message);
            quote.setResponseNote(null);
            quote.setRespondedAt(null);
            quote.setCreatedAt(LocalDateTime.now());
            RequirementQuote saved = quoteRepository.save(quote);
            auditService.record("REQUIREMENT_QUOTE_REQUESTED", "RequirementQuote", saved.getId(),
                    "requirementId=" + requirementId + "; contractorId=" + contractorId);
            notificationService.send(contractor, null, NotificationType.REQUIREMENT_INVITED,
                    "New work request",
                    requirement.getHouseOwner().getName() + " requested a quote for "
                            + requirement.getArea() + ", " + requirement.getCity(),
                    "/quotes");
        }
        return listForRequirement(requirementId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RequirementQuoteResponse> listForRequirement(int requirementId) {
        ownedRequirement(requirementId);
        return quoteRepository.findByRequirementIdOrderByCreatedAtDescIdDesc(requirementId).stream()
                .map(this::response)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RequirementQuoteResponse> inbox() {
        int contractorId = currentUser.id();
        return quoteRepository.findByContractorIdOrderByCreatedAtDescIdDesc(contractorId).stream()
                .map(this::response)
                .toList();
    }

    @Override
    @Transactional
    public RequirementQuoteResponse respond(int quoteId, RequirementQuoteRequest request) {
        RequirementQuote quote = contractorQuote(quoteId);
        if (quote.getStatus() == RequirementQuoteStatus.DECLINED
                || quote.getStatus() == RequirementQuoteStatus.WITHDRAWN) {
            throw new BadRequestException("This request is no longer open for a quote");
        }
        if (quote.getRequirement().getStatus() != RequirementStatus.OPEN) {
            throw new BadRequestException("This requirement is closed");
        }
        quote.setAmount(Money.money(request.getAmount()));
        quote.setDurationDays(request.getDurationDays());
        quote.setResponseNote(clean(request.getNote()));
        quote.setStatus(RequirementQuoteStatus.QUOTED);
        quote.setRespondedAt(LocalDateTime.now());
        RequirementQuote saved = quoteRepository.save(quote);
        auditService.record("QUOTE_SUBMITTED", "RequirementQuote", saved.getId(),
                "requirementId=" + quote.getRequirement().getId() + "; amount=" + saved.getAmount()
                        + "; durationDays=" + saved.getDurationDays());
        User contractor = currentUser.get();
        notificationService.send(quote.getRequirement().getHouseOwner(), null,
                NotificationType.QUOTE_SUBMITTED, "New quote received",
                contractor.getName() + " sent a quote of Rs " + saved.getAmount()
                        + " for " + quote.getRequirement().getArea() + ", " + quote.getRequirement().getCity(),
                "/requirements/" + quote.getRequirement().getId() + "/contractors");
        return response(saved);
    }

    @Override
    @Transactional
    public RequirementQuoteResponse decline(int quoteId, RequirementQuoteDeclineRequest request) {
        RequirementQuote quote = contractorQuote(quoteId);
        if (quote.getStatus() == RequirementQuoteStatus.WITHDRAWN) {
            throw new BadRequestException("This request was withdrawn");
        }
        quote.setStatus(RequirementQuoteStatus.DECLINED);
        quote.setResponseNote(request == null ? null : clean(request.getNote()));
        quote.setRespondedAt(LocalDateTime.now());
        RequirementQuote saved = quoteRepository.save(quote);
        auditService.record("QUOTE_DECLINED", "RequirementQuote", saved.getId(),
                "requirementId=" + quote.getRequirement().getId());
        User contractor = currentUser.get();
        notificationService.send(quote.getRequirement().getHouseOwner(), null,
                NotificationType.QUOTE_DECLINED, "Contractor declined your request",
                contractor.getName() + " declined the request for "
                        + quote.getRequirement().getArea() + ", " + quote.getRequirement().getCity(),
                "/requirements/" + quote.getRequirement().getId() + "/contractors");
        return response(saved);
    }

    @Override
    @Transactional
    public void withdraw(int requirementId, int quoteId) {
        ownedRequirement(requirementId);
        RequirementQuote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote request not found"));
        if (quote.getRequirement().getId() != requirementId) {
            throw new ResourceNotFoundException("Quote request not found");
        }
        quote.setStatus(RequirementQuoteStatus.WITHDRAWN);
        quote.setRespondedAt(LocalDateTime.now());
        quoteRepository.save(quote);
        auditService.record("REQUIREMENT_QUOTE_WITHDRAWN", "RequirementQuote", quoteId,
                "requirementId=" + requirementId);
    }

    private ProjectRequirement ownedRequirement(int requirementId) {
        ProjectRequirement requirement = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new ResourceNotFoundException("Requirement not found"));
        if (requirement.getHouseOwner() == null
                || requirement.getHouseOwner().getId() != currentUser.id()) {
            throw new AccessDeniedException("Only the owner can manage this requirement");
        }
        return requirement;
    }

    private RequirementQuote contractorQuote(int quoteId) {
        RequirementQuote quote = quoteRepository.findByIdAndContractorId(quoteId, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Quote request not found"));
        return quote;
    }

    private RequirementQuoteResponse response(RequirementQuote quote) {
        ProjectRequirement r = quote.getRequirement();
        ProjectRequirementResponse requirement = new ProjectRequirementResponse(
                r.getId(),
                DirectoryUserResponse.from(r.getHouseOwner()),
                r.getCity(),
                r.getArea(),
                r.getPincode(),
                r.getAreaSqFt(),
                r.getContractType().toString(),
                r.getDescription(),
                r.getStatus().toString(),
                r.getPostedDate()
        );
        ContractorDirectoryResponse contractor = contractorProfileService.directoryForUser(quote.getContractor());
        return RequirementQuoteResponse.from(quote, requirement, contractor);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
