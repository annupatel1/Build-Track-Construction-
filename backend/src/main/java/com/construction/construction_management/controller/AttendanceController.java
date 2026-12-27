package com.construction.construction_management.controller;

import com.construction.construction_management.dto.AttendanceBulkRequest;
import com.construction.construction_management.dto.AttendanceMusterRowResponse;
import com.construction.construction_management.dto.AttendanceRequest;
import com.construction.construction_management.dto.AttendanceResponse;
import com.construction.construction_management.service.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @PreAuthorize("hasAnyRole('CONTRACTOR','SUPERVISOR','ADMIN')")
    @PostMapping("/api/attendance/{assignmentId}")
    public AttendanceResponse markAttendance(@PathVariable int assignmentId,
                                             @Valid @RequestBody AttendanceRequest request) {
        return attendanceService.markAttendance(assignmentId, request);
    }

    @GetMapping("/api/attendance/assignment/{assignmentId}")
    public List<AttendanceResponse> getAttendanceByAssignment(@PathVariable int assignmentId) {
        return attendanceService.getAttendanceByAssignment(assignmentId);
    }

    /** Project daily muster roll for one date (defaults to today). */
    @GetMapping({"/api/projects/{projectId}/attendance", "/api/attendance/project/{projectId}"})
    public List<AttendanceMusterRowResponse> getProjectAttendance(
            @PathVariable int projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return attendanceService.getProjectAttendance(projectId, date);
    }

    @PreAuthorize("hasAnyRole('CONTRACTOR','SUPERVISOR','ADMIN')")
    @PostMapping({"/api/projects/{projectId}/attendance/bulk", "/api/attendance/project/{projectId}/bulk"})
    public List<AttendanceMusterRowResponse> saveProjectAttendance(
            @PathVariable int projectId,
            @Valid @RequestBody AttendanceBulkRequest request) {
        return attendanceService.saveProjectAttendance(projectId, request);
    }
}
