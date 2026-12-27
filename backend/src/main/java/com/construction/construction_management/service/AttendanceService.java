package com.construction.construction_management.service;

import com.construction.construction_management.dto.AttendanceBulkRequest;
import com.construction.construction_management.dto.AttendanceMusterRowResponse;
import com.construction.construction_management.dto.AttendanceRequest;
import com.construction.construction_management.dto.AttendanceResponse;

import java.time.LocalDate;
import java.util.List;

public interface AttendanceService {
    AttendanceResponse markAttendance(int assignmentId, AttendanceRequest request);
    List<AttendanceResponse> getAttendanceByAssignment(int assignmentId);
    List<AttendanceMusterRowResponse> getProjectAttendance(int projectId, LocalDate date);
    List<AttendanceMusterRowResponse> saveProjectAttendance(int projectId, AttendanceBulkRequest request);
}
