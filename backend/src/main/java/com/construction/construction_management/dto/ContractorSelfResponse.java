package com.construction.construction_management.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
public class ContractorSelfResponse {
    int id;
    String name;
    String phone;
    String email;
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
