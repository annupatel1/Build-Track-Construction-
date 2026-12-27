package com.construction.construction_management.service;

import com.construction.construction_management.dto.RequirementInviteRequest;
import com.construction.construction_management.dto.RequirementQuoteDeclineRequest;
import com.construction.construction_management.dto.RequirementQuoteRequest;
import com.construction.construction_management.dto.RequirementQuoteResponse;

import java.util.List;

public interface RequirementQuoteService {
    List<RequirementQuoteResponse> invite(int requirementId, RequirementInviteRequest request);
    List<RequirementQuoteResponse> listForRequirement(int requirementId);
    List<RequirementQuoteResponse> inbox();
    RequirementQuoteResponse respond(int quoteId, RequirementQuoteRequest request);
    RequirementQuoteResponse decline(int quoteId, RequirementQuoteDeclineRequest request);
    void withdraw(int requirementId, int quoteId);
}
