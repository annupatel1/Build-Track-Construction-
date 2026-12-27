package com.construction.construction_management.service.impl;

import com.construction.construction_management.dto.ContractorDirectoryResponse;
import com.construction.construction_management.dto.ContractorProfileRequest;
import com.construction.construction_management.dto.ContractorSelfResponse;
import com.construction.construction_management.entity.AccountStatus;
import com.construction.construction_management.entity.ContractorProfile;
import com.construction.construction_management.entity.ContractorService;
import com.construction.construction_management.entity.RoleName;
import com.construction.construction_management.entity.User;
import com.construction.construction_management.exception.BadRequestException;
import com.construction.construction_management.exception.ResourceNotFoundException;
import com.construction.construction_management.repository.ContractorProfileRepository;
import com.construction.construction_management.repository.UserRepository;
import com.construction.construction_management.security.CurrentUser;
import com.construction.construction_management.service.AuditService;
import com.construction.construction_management.service.ContractorProfileService;
import com.construction.construction_management.util.Money;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class ContractorProfileServiceImpl implements ContractorProfileService {

    private final ContractorProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;

    public ContractorProfileServiceImpl(ContractorProfileRepository profileRepository,
                                        UserRepository userRepository,
                                        CurrentUser currentUser,
                                        AuditService auditService) {
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
        this.auditService = auditService;
    }

    @Override
    @Transactional(readOnly = true)
    public ContractorSelfResponse getMine() {
        User user = currentUser.get();
        ContractorProfile profile = profileRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Complete your contractor profile first"));
        return self(profile, user);
    }

    @Override
    @Transactional
    public ContractorSelfResponse saveMine(ContractorProfileRequest request) {
        User user = currentUser.get();
        if (user.getRole() == null || user.getRole().getName() != RoleName.CONTRACTOR) {
            throw new BadRequestException("Only contractors can edit a contractor profile");
        }

        ContractorProfile profile = profileRepository.findByUserId(user.getId()).orElseGet(() -> {
            ContractorProfile created = new ContractorProfile();
            created.setUser(user);
            return created;
        });

        profile.setCity(request.getCity().trim());
        profile.setArea(clean(request.getArea()));
        profile.setPincode(clean(request.getPincode()));
        profile.setExperienceYears(request.getExperienceYears());
        profile.setRatePerSqFt(Money.money(request.getRatePerSqFt()));
        profile.setBio(cut(clean(request.getBio()), 255));
        profile.setServices(joinServices(request.getServices()));
        profile.setTeamSize(request.getTeamSize() == null ? 0 : request.getTeamSize());
        profile.setCompletedProjects(request.getCompletedProjects() == null ? 0 : request.getCompletedProjects());
        profile.setAvailable(Boolean.TRUE.equals(request.getAvailable()));

        ContractorProfile saved = profileRepository.save(profile);
        auditService.record("CONTRACTOR_PROFILE_UPDATED", "ContractorProfile", saved.getId(),
                "city=" + saved.getCity() + "; services=" + saved.getServices());
        return self(saved, user);
    }

    @Override
    @Transactional(readOnly = true)
    public ContractorDirectoryResponse getPublic(int contractorId) {
        User user = userRepository.findById(contractorId)
                .orElseThrow(() -> new ResourceNotFoundException("Contractor not found"));
        if (user.getRole() == null || user.getRole().getName() != RoleName.CONTRACTOR) {
            throw new ResourceNotFoundException("Contractor not found");
        }
        return directoryForUser(user);
    }

    @Override
    @Transactional(readOnly = true)
    public ContractorDirectoryResponse directoryForUser(User contractor) {
        ContractorProfile profile = profileRepository.findByUserId(contractor.getId()).orElse(null);
        return directory(contractor, profile);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContractorDirectoryResponse> search(String q, String city, String service,
                                                    Integer minExperience, BigDecimal maxRate,
                                                    Boolean available, Boolean verified,
                                                    String sort, Pageable pageable) {
        List<User> users = userRepository.findByRoleNameAndAccountStatus(RoleName.CONTRACTOR, AccountStatus.ACTIVE)
                .stream()
                .filter(user -> user.isPhoneVerified() || user.isEmailVerified())
                .toList();
        Map<Integer, ContractorProfile> profiles = new LinkedHashMap<>();
        profileRepository.findAll().forEach(profile -> {
            if (profile.getUser() != null) {
                profiles.put(profile.getUser().getId(), profile);
            }
        });

        String needle = normalize(q);
        String cityNeedle = normalize(city);
        String serviceNeedle = normalize(service);
        List<ContractorDirectoryResponse> result = users.stream()
                .map(user -> directory(user, profiles.get(user.getId())))
                .filter(c -> needle == null || matches(c, needle))
                .filter(c -> cityNeedle == null || normalize(c.getCity()).contains(cityNeedle)
                        || normalize(c.getAddress()).contains(cityNeedle))
                .filter(c -> serviceNeedle == null || c.getServices().stream()
                        .anyMatch(s -> normalize(s).contains(serviceNeedle)))
                .filter(c -> minExperience == null || c.getExperienceYears() >= minExperience)
                .filter(c -> maxRate == null || c.getRatePerSqFt().compareTo(maxRate) <= 0)
                .filter(c -> available == null || c.isAvailable() == available)
                .filter(c -> verified == null || c.isVerified() == verified)
                .sorted(comparator(sort))
                .toList();

        int from = (int) Math.min((long) pageable.getPageNumber() * pageable.getPageSize(), result.size());
        int to = Math.min(from + pageable.getPageSize(), result.size());
        return result.subList(from, to);
    }

    private Comparator<ContractorDirectoryResponse> comparator(String sort) {
        String key = normalize(sort);
        if ("experience".equals(key)) {
            return Comparator.comparingInt(ContractorDirectoryResponse::getExperienceYears).reversed()
                    .thenComparing(c -> normalize(c.getName()));
        }
        if ("rate_low".equals(key)) {
            return Comparator.comparing(ContractorDirectoryResponse::getRatePerSqFt)
                    .thenComparing(c -> normalize(c.getName()));
        }
        if ("rate_high".equals(key)) {
            return Comparator.comparing(ContractorDirectoryResponse::getRatePerSqFt).reversed()
                    .thenComparing(c -> normalize(c.getName()));
        }
        if ("verified".equals(key)) {
            return Comparator.comparing(ContractorDirectoryResponse::isVerified).reversed()
                    .thenComparing(Comparator.comparingInt(ContractorDirectoryResponse::getExperienceYears).reversed())
                    .thenComparing(c -> normalize(c.getName()));
        }
        return Comparator.comparing(ContractorDirectoryResponse::isVerified).reversed()
                .thenComparing(Comparator.comparingInt(ContractorDirectoryResponse::getExperienceYears).reversed())
                .thenComparing(Comparator.comparing(ContractorDirectoryResponse::isAvailable).reversed())
                .thenComparing(c -> normalize(c.getName()));
    }

    private boolean matches(ContractorDirectoryResponse c, String needle) {
        return contains(c.getName(), needle)
                || contains(c.getPhone(), needle)
                || contains(c.getAddress(), needle)
                || contains(c.getCity(), needle)
                || contains(c.getArea(), needle)
                || contains(c.getPincode(), needle)
                || contains(c.getBio(), needle)
                || c.getServices().stream().anyMatch(s -> contains(s, needle));
    }

    private ContractorDirectoryResponse directory(User user, ContractorProfile profile) {
        List<String> services = profile == null ? List.of() : csvServices(profile.getServices());
        return new ContractorDirectoryResponse(
                user.getId(),
                user.getName(),
                user.getPhone(),
                user.getAddress(),
                profile == null ? null : profile.getCity(),
                profile == null ? null : profile.getArea(),
                profile == null ? null : profile.getPincode(),
                profile == null ? 0 : profile.getExperienceYears(),
                profile == null ? BigDecimal.ZERO : profile.getRatePerSqFt(),
                profile != null && profile.isVerified(),
                profile != null && profile.isAvailable(),
                profile == null ? null : profile.getBio(),
                services,
                profile == null ? 0 : profile.getTeamSize(),
                profile == null ? 0 : profile.getCompletedProjects(),
                profile != null && !services.isEmpty() && !isBlank(profile.getCity())
        );
    }

    private ContractorSelfResponse self(ContractorProfile profile, User user) {
        List<String> services = csvServices(profile.getServices());
        return new ContractorSelfResponse(
                user.getId(),
                user.getName(),
                user.getPhone(),
                user.getEmail(),
                user.getAddress(),
                profile.getCity(),
                profile.getArea(),
                profile.getPincode(),
                profile.getExperienceYears(),
                profile.getRatePerSqFt(),
                profile.isVerified(),
                profile.isAvailable(),
                profile.getBio(),
                services,
                profile.getTeamSize(),
                profile.getCompletedProjects(),
                !services.isEmpty() && !isBlank(profile.getCity())
        );
    }

    private static List<String> csvServices(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static String joinServices(List<ContractorService> services) {
        if (services == null || services.isEmpty()) {
            return null;
        }
        Set<String> names = new LinkedHashSet<>();
        for (ContractorService service : services) {
            if (service != null) {
                names.add(service.name());
            }
        }
        return names.isEmpty() ? null : String.join(",", names);
    }

    private static boolean contains(String value, String needle) {
        return normalize(value) != null && normalize(value).contains(needle);
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String cut(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
