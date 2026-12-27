package com.construction.construction_management.repository;

import com.construction.construction_management.entity.ContractorProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ContractorProfileRepository extends JpaRepository<ContractorProfile, Integer> {
    Optional<ContractorProfile> findByUserId(int userId);

    boolean existsByUserId(int userId);
}
