package com.gii.api.controller;

import com.gii.api.service.course.CourseTimetableManagementService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class CourseTimetableApiController implements CourseTimetableApi {
  private final CourseTimetableManagementService service;

  @Override
  public Timetable get(UUID courseId) {
    return service.get(courseId);
  }

  @Override
  public Timetable save(UUID courseId, SaveTimetable request) {
    return service.save(courseId, request);
  }
}
