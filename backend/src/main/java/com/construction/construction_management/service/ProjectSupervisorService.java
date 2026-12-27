package com.construction.construction_management.service;

import com.construction.construction_management.dto.ProjectSupervisorRequest;
import com.construction.construction_management.dto.ProjectSupervisorResponse;

import java.util.List;

public interface ProjectSupervisorService {
    List<ProjectSupervisorResponse> list(int projectId);
    ProjectSupervisorResponse assign(int projectId, ProjectSupervisorRequest request);
    void remove(int projectId, int membershipId);
}
