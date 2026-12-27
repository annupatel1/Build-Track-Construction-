package com.construction.construction_management.controller;

import com.construction.construction_management.dto.MessageResponse;
import com.construction.construction_management.dto.ProjectSupervisorRequest;
import com.construction.construction_management.dto.ProjectSupervisorResponse;
import com.construction.construction_management.service.ProjectSupervisorService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/projects/{projectId}/supervisors")
public class ProjectSupervisorController {

    private final ProjectSupervisorService supervisorService;

    public ProjectSupervisorController(ProjectSupervisorService supervisorService) {
        this.supervisorService = supervisorService;
    }

    @GetMapping
    public List<ProjectSupervisorResponse> list(@PathVariable int projectId) {
        return supervisorService.list(projectId);
    }

    @PreAuthorize("hasAnyRole('HOUSE_OWNER','CONTRACTOR','ADMIN')")
    @PostMapping
    public ProjectSupervisorResponse assign(@PathVariable int projectId,
                                            @Valid @RequestBody ProjectSupervisorRequest request) {
        return supervisorService.assign(projectId, request);
    }

    @PreAuthorize("hasAnyRole('HOUSE_OWNER','CONTRACTOR','ADMIN')")
    @DeleteMapping("/{membershipId}")
    public MessageResponse remove(@PathVariable int projectId, @PathVariable int membershipId) {
        supervisorService.remove(projectId, membershipId);
        return new MessageResponse("Supervisor removed from the project");
    }
}
