package com.gii.api.service.payment;

import com.gii.common.entity.course.Course;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** A checkout may purchase only one offering of each academic course definition. */
@Service
public class CheckoutCourseSelectionService {

  public void validate(List<Course> courses) {
    Map<UUID, UUID> offeringByTemplate = new HashMap<>();
    for (Course course : courses) {
      UUID previous = offeringByTemplate.putIfAbsent(course.getTemplate().getId(), course.getId());
      if (previous != null && !previous.equals(course.getId())) {
        throw new ResponseStatusException(
            HttpStatus.CONFLICT, "Choose only one offering of the same course");
      }
    }
  }
}
