package com.gii.api.service.collection;

import com.gii.common.entity.collection.CollectionEnrollment;
import com.gii.common.entity.course.Course;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.order.OrderItemCourseRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PurchasedCollectionCoursesService {

  private final OrderItemCourseRepository orderItemCourseRepository;
  private final CollectionCourseRepository collectionCourseRepository;
  private final com.gii.common.repository.course.CourseRepository courseRepository;
  private final com.gii.common.repository.course.CourseTemplateRepository templates;
  private final com.gii.common.repository.academic.ProgramCourseRegistrationRepository
      registrations;

  public List<Course> resolve(CollectionEnrollment enrollment) {
    return resolveItems(enrollment).stream().map(PurchasedCourse::course).toList();
  }

  public List<PurchasedCourse> resolveItems(CollectionEnrollment enrollment) {
    java.util.Map<java.util.UUID, PurchasedCourse> byTemplate = new java.util.LinkedHashMap<>();
    for (var original : resolveRequiredItems(enrollment)) {
      byTemplate.put(original.course().getTemplate().getId(), original);
    }
    for (var row :
        collectionCourseRepository.findByCollection_IdOrderByPositionAsc(
            enrollment.getCollection().getId())) {
      byTemplate.putIfAbsent(
          row.getTemplate().getId(), new PurchasedCourse(displayCourse(row), false));
    }
    for (var r :
        registrations.findByProgramEnrollmentIdAndStatus(
            enrollment.getId(), com.gii.common.enums.ProgramRegistrationStatus.ACTIVE)) {
      byTemplate.putIfAbsent(
          r.getCourseTemplateId(),
          new PurchasedCourse(r.getEnrollment().getCourse(), r.isMandatory()));
    }
    return List.copyOf(byTemplate.values());
  }

  public List<PurchasedCourse> resolveRequiredItems(CollectionEnrollment enrollment) {
    if (enrollment.getProgramSnapshot() != null) {
      var snapshot = enrollment.getProgramSnapshot();
      var courses =
          courseRepository.findAllById(snapshot.courses().stream().map(c -> c.courseId()).toList());
      var byId = courses.stream().collect(java.util.stream.Collectors.toMap(Course::getId, c -> c));
      return snapshot.courses().stream()
          .map(c -> {
            var offering = byId.get(c.courseId());
            if (offering == null) {
              offering =
                  templates
                      .findById(c.courseTemplateId())
                      .map(this::displayDefinition)
                      .orElse(null);
            }
            return offering == null ? null : new PurchasedCourse(offering, c.mandatory());
          })
          .filter(java.util.Objects::nonNull)
          .toList();
    }
    if (enrollment.getSourceOrderItem() != null) {
      List<PurchasedCourse> snapshot =
          orderItemCourseRepository
              .findByOrderItemIdOrderByPositionAsc(enrollment.getSourceOrderItem().getId())
              .stream()
              .map(row ->
                  new PurchasedCourse(row.getCourse(), !Boolean.FALSE.equals(row.getIsMandatory())))
              .toList();
      if (!snapshot.isEmpty()) {
        return snapshot;
      }
    }
    return collectionCourseRepository
        .findByCollection_IdOrderByPositionAsc(enrollment.getCollection().getId())
        .stream()
        .map(row ->
            new PurchasedCourse(displayCourse(row), !Boolean.FALSE.equals(row.getIsMandatory())))
        .toList();
  }

  private Course displayCourse(com.gii.common.entity.collection.CollectionCourse row) {
    return row.getCourse() == null ? displayDefinition(row.getTemplate()) : row.getCourse();
  }

  /**
   * Presentation only: never used as an enrollment target; registration selects a real offering.
   */
  private Course displayDefinition(com.gii.common.entity.course.CourseTemplate template) {
    var display =
        Course.builder()
            .id(template.getId())
            .template(template)
            .slug(template.getSlug())
            .studyMode(template.getStudyMode())
            .status(template.getStatus())
            .build();
    display.initializeFromBlueprint();
    return display;
  }

  public record PurchasedCourse(Course course, boolean mandatory) {}
}
