package com.construction.construction_management.service.impl;

import com.construction.construction_management.dto.ProjectSupervisorRequest;
import com.construction.construction_management.dto.ProjectSupervisorResponse;
import com.construction.construction_management.entity.AccountStatus;
import com.construction.construction_management.entity.NotificationType;
import com.construction.construction_management.entity.Project;
import com.construction.construction_management.entity.ProjectMemberRole;
import com.construction.construction_management.entity.ProjectMembership;
import com.construction.construction_management.entity.Role;
import com.construction.construction_management.entity.RoleName;
import com.construction.construction_management.entity.User;
import com.construction.construction_management.exception.BadRequestException;
import com.construction.construction_management.exception.ConflictException;
import com.construction.construction_management.exception.ResourceNotFoundException;
import com.construction.construction_management.repository.ProjectMembershipRepository;
import com.construction.construction_management.repository.RoleRepository;
import com.construction.construction_management.repository.UserRepository;
import com.construction.construction_management.security.CurrentUser;
import com.construction.construction_management.service.AccessGuard;
import com.construction.construction_management.service.AuditService;
import com.construction.construction_management.service.NotificationService;
import com.construction.construction_management.service.ProjectSupervisorService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ProjectSupervisorServiceImpl implements ProjectSupervisorService {

    private final ProjectMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AccessGuard guard;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final NotificationService notificationService;

    public ProjectSupervisorServiceImpl(ProjectMembershipRepository membershipRepository,
                                        UserRepository userRepository,
                                        RoleRepository roleRepository,
                                        AccessGuard guard,
                                        CurrentUser currentUser,
                                        AuditService auditService,
                                        NotificationService notificationService) {
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.guard = guard;
        this.currentUser = currentUser;
        this.auditService = auditService;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectSupervisorResponse> list(int projectId) {
        guard.projectForSiteRead(projectId);
        return membershipRepository
                .findByProjectIdAndRoleAndActiveTrueOrderByIdAsc(projectId, ProjectMemberRole.SUPERVISOR)
                .stream()
                .map(ProjectSupervisorResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public ProjectSupervisorResponse assign(int projectId, ProjectSupervisorRequest request) {
        Project project = guard.projectForOwnerOrContractor(projectId);
        User actor = currentUser.get();
        String phone = request.getPhone().trim();
        String name = request.getName().trim();

        User supervisor = userRepository.findByPhone(phone).orElse(null);
        if (supervisor != null) {
            if (supervisor.getRole() == null || supervisor.getRole().getName() != RoleName.SUPERVISOR) {
                throw new ConflictException("This mobile number already belongs to a different account");
            }
            if (supervisor.getAccountStatus() != AccountStatus.ACTIVE) {
                throw new BadRequestException("This supervisor account is not active");
            }
        } else {
            Role supervisorRole = roleRepository.findByName(RoleName.SUPERVISOR)
                    .orElseThrow(() -> new ResourceNotFoundException("Supervisor role not found"));
            supervisor = new User();
            supervisor.setName(name);
            supervisor.setPhone(phone);
            supervisor.setAddress(project.getLocation() == null ? "" : project.getLocation());
            supervisor.setRole(supervisorRole);
            // Like a worker added by a contractor, they can register later with this phone number.
            supervisor.setPhoneVerified(false);
            supervisor.setEmailVerified(false);
            supervisor.setCreatedByContractor(actor.getRole().getName() == RoleName.CONTRACTOR ? actor : null);
            supervisor = userRepository.save(supervisor);
        }

        ProjectMembership membership = membershipRepository
                .findByProjectIdAndUserId(projectId, supervisor.getId())
                .orElseGet(ProjectMembership::new);
        if (membership.getId() != 0 && membership.getRole() != ProjectMemberRole.SUPERVISOR) {
            throw new ConflictException("This user is already a member of this project in another role");
        }
        if (membership.getId() != 0 && membership.isActive()) {
            throw new ConflictException("This supervisor is already assigned to the project");
        }

        membership.setProject(project);
        membership.setUser(supervisor);
        membership.setRole(ProjectMemberRole.SUPERVISOR);
        membership.setPermissions("ATTENDANCE_MARK");
        membership.setInvitedBy(actor);
        membership.setActive(true);
        membership.setRemovedAt(null);
        if (membership.getCreatedAt() == null) {
            membership.setCreatedAt(LocalDateTime.now());
        }
        ProjectMembership saved = membershipRepository.save(membership);
        auditService.record("SUPERVISOR_ASSIGNED", "ProjectMembership", saved.getId(),
                "projectId=" + projectId + "; supervisorId=" + supervisor.getId() + "; phone=" + phone);
        notificationService.send(supervisor, project, NotificationType.SUPERVISOR_ASSIGNED,
                "You are assigned as site supervisor",
                actor.getName() + " added you as site supervisor for " + project.getTitle(),
                "/projects/" + projectId);
        return ProjectSupervisorResponse.from(saved);
    }

    @Override
    @Transactional
    public void remove(int projectId, int membershipId) {
        guard.projectForOwnerOrContractor(projectId);
        ProjectMembership membership = membershipRepository.findByIdAndProjectId(membershipId, projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Supervisor assignment not found"));
        if (membership.getRole() != ProjectMemberRole.SUPERVISOR) {
            throw new BadRequestException("This project member is not a supervisor");
        }
        if (!membership.isActive()) {
            return;
        }
        membership.setActive(false);
        membership.setRemovedAt(LocalDateTime.now());
        membershipRepository.save(membership);
        auditService.record("SUPERVISOR_REMOVED", "ProjectMembership", membershipId,
                "projectId=" + projectId + "; supervisorId=" + membership.getUser().getId());
    }
}
