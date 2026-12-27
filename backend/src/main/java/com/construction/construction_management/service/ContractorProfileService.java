package com.construction.construction_management.service;

import com.construction.construction_management.dto.ContractorDirectoryResponse;
import com.construction.construction_management.dto.ContractorProfileRequest;
import com.construction.construction_management.dto.ContractorSelfResponse;
import com.construction.construction_management.entity.User;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.util.List;

public interface ContractorProfileService {
    ContractorSelfResponse getMine();
    ContractorSelfResponse saveMine(ContractorProfileRequest request);
    ContractorDirectoryResponse getPublic(int contractorId);
    ContractorDirectoryResponse directoryForUser(User contractor);
    List<ContractorDirectoryResponse> search(String q, String city, String service,
                                              Integer minExperience, BigDecimal maxRate,
                                              Boolean available, Boolean verified,
                                              String sort, Pageable pageable);
}
