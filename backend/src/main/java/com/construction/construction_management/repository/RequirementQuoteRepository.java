package com.construction.construction_management.repository;

import com.construction.construction_management.entity.RequirementQuote;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RequirementQuoteRepository extends JpaRepository<RequirementQuote, Integer> {

    Optional<RequirementQuote> findByRequirementIdAndContractorId(int requirementId, int contractorId);

    @EntityGraph(attributePaths = {"requirement", "requirement.houseOwner", "contractor"})
    List<RequirementQuote> findByRequirementIdOrderByCreatedAtDescIdDesc(int requirementId);

    @EntityGraph(attributePaths = {"requirement", "requirement.houseOwner", "contractor"})
    List<RequirementQuote> findByContractorIdOrderByCreatedAtDescIdDesc(int contractorId);

    @EntityGraph(attributePaths = {"requirement", "requirement.houseOwner", "contractor"})
    Optional<RequirementQuote> findByIdAndContractorId(int id, int contractorId);
}
