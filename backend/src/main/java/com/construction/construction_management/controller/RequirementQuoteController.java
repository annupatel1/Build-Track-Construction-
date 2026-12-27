package com.construction.construction_management.controller;

import com.construction.construction_management.dto.MessageResponse;
import com.construction.construction_management.dto.RequirementInviteRequest;
import com.construction.construction_management.dto.RequirementQuoteDeclineRequest;
import com.construction.construction_management.dto.RequirementQuoteRequest;
import com.construction.construction_management.dto.RequirementQuoteResponse;
import com.construction.construction_management.service.RequirementQuoteService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RequirementQuoteController {

    private final RequirementQuoteService quoteService;

    public RequirementQuoteController(RequirementQuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @PreAuthorize("hasRole('HOUSE_OWNER')")
    @PostMapping("/requirements/{requirementId}/quotes")
    public List<RequirementQuoteResponse> invite(@PathVariable int requirementId,
                                                 @Valid @RequestBody RequirementInviteRequest request) {
        return quoteService.invite(requirementId, request);
    }

    @PreAuthorize("hasRole('HOUSE_OWNER')")
    @GetMapping("/requirements/{requirementId}/quotes")
    public List<RequirementQuoteResponse> list(@PathVariable int requirementId) {
        return quoteService.listForRequirement(requirementId);
    }

    @PreAuthorize("hasRole('HOUSE_OWNER')")
    @DeleteMapping("/requirements/{requirementId}/quotes/{quoteId}")
    public MessageResponse withdraw(@PathVariable int requirementId, @PathVariable int quoteId) {
        quoteService.withdraw(requirementId, quoteId);
        return new MessageResponse("Request withdrawn");
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @GetMapping("/quotes/inbox")
    public List<RequirementQuoteResponse> inbox() {
        return quoteService.inbox();
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @PostMapping("/quotes/{quoteId}/respond")
    public RequirementQuoteResponse respond(@PathVariable int quoteId,
                                            @Valid @RequestBody RequirementQuoteRequest request) {
        return quoteService.respond(quoteId, request);
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @PostMapping("/quotes/{quoteId}/decline")
    public RequirementQuoteResponse decline(@PathVariable int quoteId,
                                            @Valid @RequestBody(required = false) RequirementQuoteDeclineRequest request) {
        return quoteService.decline(quoteId, request);
    }
}
