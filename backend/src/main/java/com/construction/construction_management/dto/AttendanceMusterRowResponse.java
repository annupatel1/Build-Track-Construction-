package com.construction.construction_management.dto;

import com.construction.construction_management.entity.LabourAssignment;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDate;

/** One active worker row in the project's daily muster roll. */
@Getter
@AllArgsConstructor
public class AttendanceMusterRowResponse {
    int assignmentId;
    DirectoryUserResponse labour;
    String assignmentStatus;
    LocalDate assignedDate;
    AttendanceResponse attendance;
}
