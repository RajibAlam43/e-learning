package com.gii.api.controller;

import com.gii.common.dto.course.WeeklyClassTime;
import com.gii.common.service.payment.CourseTimetableService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

@Tag(name = "Offering timetables")
@RequestMapping("/admin/courses/{courseId}/timetable")
@PreAuthorize("@courseContentAccessService.course(#courseId, authentication)")
public interface CourseTimetableApi {
  record SaveTimetable(String timezone, List<WeeklyClassTime> weeklyTimetable) {}

  record Timetable(
      String timezone,
      Instant startsAt,
      Instant endsAt,
      List<WeeklyClassTime> weeklyTimetable,
      boolean enrollmentReady,
      List<CourseTimetableService.Warning> warnings) {}

  @GetMapping
  @Operation(summary = "Read an offering's weekly timetable and affected-student warnings")
  Timetable get(@PathVariable UUID courseId);

  @PutMapping
  @Operation(summary = "Save teaching times; warn without blocking changes that affect students")
  Timetable save(@PathVariable UUID courseId, @RequestBody SaveTimetable request);
}
