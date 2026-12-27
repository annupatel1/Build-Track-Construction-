package com.construction.construction_management;

import com.construction.construction_management.entity.AccountStatus;
import com.construction.construction_management.entity.AssignmentStatus;
import com.construction.construction_management.entity.ContractType;
import com.construction.construction_management.entity.LabourAssignment;
import com.construction.construction_management.entity.Project;
import com.construction.construction_management.entity.ProjectRequirement;
import com.construction.construction_management.entity.ProjectStatus;
import com.construction.construction_management.entity.RequirementStatus;
import com.construction.construction_management.entity.Role;
import com.construction.construction_management.entity.RoleName;
import com.construction.construction_management.entity.User;
import com.construction.construction_management.repository.LabourAssignmentRepository;
import com.construction.construction_management.repository.ProjectRepository;
import com.construction.construction_management.repository.ProjectRequirementRepository;
import com.construction.construction_management.repository.RoleRepository;
import com.construction.construction_management.repository.UserRepository;
import com.construction.construction_management.security.JwtUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SupervisorDiscoveryIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired RoleRepository roleRepository;
    @Autowired ProjectRepository projectRepository;
    @Autowired ProjectRequirementRepository requirementRepository;
    @Autowired LabourAssignmentRepository assignmentRepository;
    @Autowired JwtUtil jwtUtil;

    private User user(RoleName roleName, String phone, String email) {
        Role role = roleRepository.findByName(roleName).orElseThrow();
        User user = new User();
        user.setName(roleName + " " + phone);
        user.setPhone(phone);
        user.setEmail(email);
        user.setPassword("not-used-in-these-tests");
        user.setAddress("Indore");
        user.setRole(role);
        user.setPhoneVerified(false);
        user.setEmailVerified(true);
        user.setAccountStatus(AccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    private String token(User user) {
        return "Bearer " + jwtUtil.generateToken(user.getId(), user.getTokenVersion());
    }

    private Project project(User owner, User contractor, String title) {
        Project project = new Project();
        project.setHouseOwner(owner);
        project.setContractor(contractor);
        project.setTitle(title);
        project.setLocation("Indore");
        project.setAreaSqFt(new BigDecimal("1000.00"));
        project.setRatePerSqFt(new BigDecimal("1200.00"));
        project.setTotalEstimatedCost(new BigDecimal("1200000.00"));
        project.setContractType(ContractType.LABOUR_ONLY);
        project.setStatus(ProjectStatus.ONGOING);
        project.setStartDate(LocalDate.now());
        return projectRepository.saveAndFlush(project);
    }

    @Test
    void contractorProfileSupportsDiscoveryFiltersForEmailVerifiedAccounts() throws Exception {
        User owner = user(RoleName.HOUSE_OWNER, "9200000001", "owner@example.com");
        User contractor = user(RoleName.CONTRACTOR, "9200000002", "contractor@example.com");

        mockMvc.perform(put("/api/contractors/me")
                        .header("Authorization", token(contractor))
                        .contentType("application/json")
                        .content("""
                                {
                                  "city": "Indore",
                                  "area": "Vijay Nagar",
                                  "pincode": "452010",
                                  "experienceYears": 7,
                                  "ratePerSqFt": 1500,
                                  "bio": "Residential construction and plumbing team",
                                  "services": ["NEW_CONSTRUCTION", "PLUMBING"],
                                  "teamSize": 8,
                                  "completedProjects": 4,
                                  "available": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profileComplete").value(true))
                .andExpect(jsonPath("$.services", hasItems("NEW_CONSTRUCTION", "PLUMBING")));

        mockMvc.perform(get("/api/directory/contractors")
                        .param("city", "indore")
                        .param("service", "PLUMBING")
                        .param("minExperience", "5")
                        .param("maxRate", "2000")
                        .param("available", "true")
                        .param("verified", "false")
                        .header("Authorization", token(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(contractor.getId()))
                .andExpect(jsonPath("$[0].phone").value("9200000002"))
                .andExpect(jsonPath("$[0].services", hasItems("NEW_CONSTRUCTION", "PLUMBING")));

        mockMvc.perform(get("/api/directory/contractors")
                        .param("service", "ELECTRICAL")
                        .header("Authorization", token(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void supervisorCanMarkMusterRollOnlyOnAssignedProject() throws Exception {
        User owner = user(RoleName.HOUSE_OWNER, "9200000011", "sup-owner@example.com");
        User contractor = user(RoleName.CONTRACTOR, "9200000012", "sup-contractor@example.com");
        User supervisor = user(RoleName.SUPERVISOR, "9200000013", "supervisor@example.com");
        User labour = user(RoleName.LABOUR, "9200000014", "labour@example.com");
        Project project = project(owner, contractor, "Assigned site");
        Project otherProject = project(owner, contractor, "Other site");

        LabourAssignment assignment = new LabourAssignment();
        assignment.setLabour(labour);
        assignment.setProject(project);
        assignment.setDailyRate(new BigDecimal("600.00"));
        assignment.setStatus(AssignmentStatus.ASSIGNED);
        assignment.setAssignedDate(LocalDate.now().minusDays(2));
        assignment.setAdvanceTaken(BigDecimal.ZERO);
        assignment = assignmentRepository.saveAndFlush(assignment);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/supervisors")
                        .header("Authorization", token(owner))
                        .contentType("application/json")
                        .content("""
                                {"name": "Site Supervisor", "phone": "9200000013"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(supervisor.getId()));

        mockMvc.perform(get("/api/projects/" + project.getId() + "/attendance")
                        .header("Authorization", token(supervisor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].assignmentId").value(assignment.getId()))
                .andExpect(jsonPath("$[0].labour.name").value(labour.getName()));

        mockMvc.perform(post("/api/attendance/project/" + project.getId() + "/bulk")
                        .header("Authorization", token(supervisor))
                        .contentType("application/json")
                        .content("""
                                {"date": "%s", "entries": [{"assignmentId": %d, "status": "FULL_DAY", "overtimeHours": 0}]}
                                """.formatted(LocalDate.now(), assignment.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].attendance.status").value("FULL_DAY"))
                .andExpect(jsonPath("$[0].attendance.markedByName").value(supervisor.getName()));

        mockMvc.perform(post("/api/attendance/project/" + project.getId() + "/bulk")
                        .header("Authorization", token(supervisor))
                        .contentType("application/json")
                        .content("""
                                {"date": "%s", "entries": [{"assignmentId": %d, "status": "HALF_DAY", "overtimeHours": 0}]}
                                """.formatted(LocalDate.now(), assignment.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].attendance.status").value("HALF_DAY"));

        mockMvc.perform(get("/api/attendance/project/" + otherProject.getId())
                        .header("Authorization", token(supervisor)))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanInviteMultipleContractorsAndCompareQuotes() throws Exception {
        User owner = user(RoleName.HOUSE_OWNER, "9200000021", "quote-owner@example.com");
        User contractor1 = user(RoleName.CONTRACTOR, "9200000022", "quote-c1@example.com");
        User contractor2 = user(RoleName.CONTRACTOR, "9200000023", "quote-c2@example.com");

        ProjectRequirement requirement = new ProjectRequirement();
        requirement.setHouseOwner(owner);
        requirement.setCity("Indore");
        requirement.setArea("Vijay Nagar");
        requirement.setPincode("452010");
        requirement.setAreaSqFt(new BigDecimal("1200.00"));
        requirement.setContractType(ContractType.LABOUR_MATERIAL);
        requirement.setDescription("Need a contractor for a 2BHK house");
        requirement.setStatus(RequirementStatus.OPEN);
        requirement.setPostedDate(LocalDate.now());
        requirement = requirementRepository.saveAndFlush(requirement);

        String inviteResponse = mockMvc.perform(post("/api/requirements/" + requirement.getId() + "/quotes")
                        .header("Authorization", token(owner))
                        .contentType("application/json")
                        .content("""
                                {"contractorIds": [%d, %d], "message": "Please visit this week"}
                                """.formatted(contractor1.getId(), contractor2.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].status", hasItems("REQUESTED")))
                .andReturn().getResponse().getContentAsString();

        JsonNode quotes = new ObjectMapper().readTree(inviteResponse);
        int contractor1QuoteId = -1;
        for (JsonNode q : quotes) {
            if (q.get("contractor").get("id").asInt() == contractor1.getId()) {
                contractor1QuoteId = q.get("id").asInt();
            }
        }

        mockMvc.perform(get("/api/quotes/inbox")
                        .header("Authorization", token(contractor1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].requirement.id").value(requirement.getId()));

        mockMvc.perform(post("/api/quotes/" + contractor1QuoteId + "/respond")
                        .header("Authorization", token(contractor1))
                        .contentType("application/json")
                        .content("""
                                {"amount": 850000, "durationDays": 120, "note": "Includes material and finishing"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("QUOTED"))
                .andExpect(jsonPath("$.durationDays").value(120));

        mockMvc.perform(get("/api/requirements/" + requirement.getId() + "/quotes")
                        .header("Authorization", token(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[*].status", hasItems("QUOTED", "REQUESTED")));
    }
}
