package com.construction.construction_management.dto;

import com.construction.construction_management.entity.ProjectMembership;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

/** A site supervisor assigned to a project. Contact details are visible to the project team. */
@Getter
@AllArgsConstructor
public class ProjectSupervisorResponse {
    int membershipId;
    int userId;
    String name;
    String phone;
    String address;
    LocalDateTime joinedAt;

    public static ProjectSupervisorResponse from(ProjectMembership membership) {
        return new ProjectSupervisorResponse(
                membership.getId(),
                membership.getUser().getId(),
                membership.getUser().getName(),
                membership.getUser().getPhone(),
                membership.getUser().getAddress(),
                membership.getCreatedAt()
        );
    }
}
