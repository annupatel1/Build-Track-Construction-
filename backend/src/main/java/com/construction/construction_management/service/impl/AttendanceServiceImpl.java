package com.construction.construction_management.service.impl;

import com.construction.construction_management.dto.AttendanceBulkRequest;
import com.construction.construction_management.dto.AttendanceEntryRequest;
import com.construction.construction_management.dto.AttendanceMusterRowResponse;
import com.construction.construction_management.dto.AttendanceRequest;
import com.construction.construction_management.dto.AttendanceResponse;
import com.construction.construction_management.dto.DirectoryUserResponse;
import com.construction.construction_management.entity.AssignmentStatus;
import com.construction.construction_management.entity.Attendance;
import com.construction.construction_management.entity.AttendanceStatus;
import com.construction.construction_management.entity.LabourAssignment;
import com.construction.construction_management.entity.Project;
import com.construction.construction_management.exception.BadRequestException;
import com.construction.construction_management.exception.ConflictException;
import com.construction.construction_management.repository.AttendanceRepository;
import com.construction.construction_management.repository.LabourAssignmentRepository;
import com.construction.construction_management.security.CurrentUser;
import com.construction.construction_management.service.AccessGuard;
import com.construction.construction_management.service.AttendanceService;
import com.construction.construction_management.service.AuditService;
import com.construction.construction_management.util.Money;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
public class AttendanceServiceImpl implements AttendanceService {

    private final AttendanceRepository attendanceRepository;
    private final LabourAssignmentRepository assignmentRepository;
    private final AccessGuard guard;
    private final AuditService auditService;
    private final CurrentUser currentUser;

    public AttendanceServiceImpl(AttendanceRepository attendanceRepository,
                                 LabourAssignmentRepository assignmentRepository,
                                 AccessGuard guard,
                                 AuditService auditService,
                                 CurrentUser currentUser) {
        this.attendanceRepository = attendanceRepository;
        this.assignmentRepository = assignmentRepository;
        this.guard = guard;
        this.auditService = auditService;
        this.currentUser = currentUser;
    }

    private AttendanceResponse toResponse(Attendance a) {
        return new AttendanceResponse(
                a.getId(),
                a.getLabourAssignment().getId(),
                a.getDate(),
                a.getStatus().toString(),
                a.getOvertimeHours(),
                a.getMarkedBy() == null ? null : a.getMarkedBy().getId(),
                a.getMarkedBy() == null ? null : a.getMarkedBy().getName()
        );
    }

    private void applyStatus(Attendance attendance, AttendanceStatus status, BigDecimal overtimeHours) {
        attendance.setStatus(status);
        attendance.setOvertimeHours(status == AttendanceStatus.OVERTIME
                ? Money.money(overtimeHours == null ? BigDecimal.ZERO : overtimeHours)
                : BigDecimal.ZERO);
    }

    @Override
    @Transactional
    public AttendanceResponse markAttendance(int assignmentId, AttendanceRequest request) {
        LabourAssignment assignment = guard.assignmentForAttendanceManage(assignmentId);

        if (assignment.getStatus() != AssignmentStatus.ASSIGNED) {
            throw new BadRequestException("Attendance can only be marked for active assignments");
        }
        if (request.getDate().isAfter(LocalDate.now())) {
            throw new BadRequestException("Attendance cannot be marked for a future date");
        }
        if (attendanceRepository.existsByLabourAssignmentIdAndDate(assignmentId, request.getDate())) {
            throw new ConflictException("Attendance is already marked for this date");
        }

        Attendance attendance = new Attendance();
        attendance.setLabourAssignment(assignment);
        attendance.setDate(request.getDate());
        applyStatus(attendance, request.getStatus(), request.getOvertimeHours());
        attendance.setMarkedBy(currentUser.get());

        Attendance saved = attendanceRepository.save(attendance);
        auditService.record("ATTENDANCE_MARKED", "Attendance", saved.getId(),
                "assignmentId=" + assignmentId + "; date=" + saved.getDate()
                        + "; status=" + saved.getStatus() + "; overtimeHours=" + saved.getOvertimeHours());
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceResponse> getAttendanceByAssignment(int assignmentId) {
        guard.assignmentForAttendance(assignmentId);
        return attendanceRepository.findByLabourAssignmentId(assignmentId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttendanceMusterRowResponse> getProjectAttendance(int projectId, LocalDate date) {
        guard.projectForSiteRead(projectId);
        LocalDate day = date == null ? LocalDate.now() : date;
        return activeAssignments(projectId).stream()
                .map(assignment -> new AttendanceMusterRowResponse(
                        assignment.getId(),
                        DirectoryUserResponse.from(assignment.getLabour()),
                        assignment.getStatus().name(),
                        assignment.getAssignedDate(),
                        attendanceRepository.findByLabourAssignmentIdAndDate(assignment.getId(), day)
                                .map(this::toResponse)
                                .orElse(null)
                ))
                .toList();
    }

    @Override
    @Transactional
    public List<AttendanceMusterRowResponse> saveProjectAttendance(int projectId, AttendanceBulkRequest request) {
        Project project = guard.projectForAttendanceManage(projectId);
        if (request.getDate().isAfter(LocalDate.now())) {
            throw new BadRequestException("Attendance cannot be marked for a future date");
        }
        List<LabourAssignment> active = activeAssignments(projectId);
        if (active.isEmpty()) {
            throw new BadRequestException("No active labour is assigned to this project");
        }
        for (AttendanceEntryRequest entry : request.getEntries()) {
            LabourAssignment assignment = active.stream()
                    .filter(a -> a.getId() == entry.getAssignmentId())
                    .findFirst()
                    .orElseThrow(() -> new BadRequestException(
                            "One of the selected workers is not active on this project"));
            Attendance attendance = attendanceRepository
                    .findByLabourAssignmentIdAndDate(assignment.getId(), request.getDate())
                    .orElse(null);
            if (attendance == null) {
                attendance = new Attendance();
                attendance.setLabourAssignment(assignment);
                attendance.setDate(request.getDate());
                applyStatus(attendance, entry.getStatus(), entry.getOvertimeHours());
                attendance.setMarkedBy(currentUser.get());
                Attendance saved = attendanceRepository.save(attendance);
                auditService.record("ATTENDANCE_MARKED", "Attendance", saved.getId(),
                        "projectId=" + project.getId() + "; assignmentId=" + assignment.getId()
                                + "; date=" + saved.getDate() + "; status=" + saved.getStatus()
                                + "; by=" + currentUser.get().getRole().getName());
            } else {
                AttendanceStatus oldStatus = attendance.getStatus();
                BigDecimal oldOvertime = attendance.getOvertimeHours();
                applyStatus(attendance, entry.getStatus(), entry.getOvertimeHours());
                attendance.setMarkedBy(currentUser.get());
                Attendance saved = attendanceRepository.save(attendance);
                auditService.record("ATTENDANCE_UPDATED", "Attendance", saved.getId(),
                        "projectId=" + project.getId() + "; assignmentId=" + assignment.getId()
                                + "; date=" + saved.getDate() + "; old=" + oldStatus + "/" + oldOvertime
                                + "; new=" + saved.getStatus() + "/" + saved.getOvertimeHours()
                                + "; by=" + currentUser.get().getRole().getName());
            }
        }
        return getProjectAttendance(projectId, request.getDate());
    }

    private List<LabourAssignment> activeAssignments(int projectId) {
        return assignmentRepository.findByProjectId(projectId).stream()
                .filter(a -> a.getStatus() == AssignmentStatus.ASSIGNED)
                .sorted(Comparator.comparing(a -> {
                    String name = a.getLabour() == null ? null : a.getLabour().getName();
                    return name == null ? "" : name.toLowerCase();
                }))
                .toList();
    }
}
