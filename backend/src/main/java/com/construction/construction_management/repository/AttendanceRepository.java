package com.construction.construction_management.repository;

import com.construction.construction_management.entity.Attendance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Integer> {
    List<Attendance> findByLabourAssignmentId(int labourAssignmentId);
    boolean existsByLabourAssignmentIdAndDate(int labourAssignmentId, LocalDate date);
    Optional<Attendance> findByLabourAssignmentIdAndDate(int labourAssignmentId, LocalDate date);
}
