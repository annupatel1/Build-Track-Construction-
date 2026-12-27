package com.construction.construction_management.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

/** Public contractor card shown to house owners. Phone is shared because owners call contractors directly. */
@Getter
@Setter
@AllArgsConstructor
public class ContractorDirectoryResponse {
    int id;
    String name;
    String phone;
    String address;
    String city;
    String area;
    String pincode;
    int experienceYears;
    BigDecimal ratePerSqFt;
    boolean verified;
    boolean available;
    String bio;
    List<String> services;
    int teamSize;
    int completedProjects;
    boolean profileComplete;
}
