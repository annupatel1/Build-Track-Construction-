package com.construction.construction_management.controller;

import com.construction.construction_management.dto.ContractorDirectoryResponse;
import com.construction.construction_management.dto.ContractorProfileRequest;
import com.construction.construction_management.dto.ContractorSelfResponse;
import com.construction.construction_management.service.ContractorProfileService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/contractors")
public class ContractorProfileController {

    private final ContractorProfileService contractorProfileService;

    public ContractorProfileController(ContractorProfileService contractorProfileService) {
        this.contractorProfileService = contractorProfileService;
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @GetMapping("/me")
    public ContractorSelfResponse getMine() {
        return contractorProfileService.getMine();
    }

    @PreAuthorize("hasRole('CONTRACTOR')")
    @PutMapping("/me")
    public ContractorSelfResponse saveMine(@Valid @RequestBody ContractorProfileRequest request) {
        return contractorProfileService.saveMine(request);
    }

    @GetMapping("/{contractorId}")
    public ContractorDirectoryResponse getPublic(@PathVariable int contractorId) {
        return contractorProfileService.getPublic(contractorId);
    }
}
