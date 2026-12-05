package com.gii.common.entity.collection;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gii.common.entity.course.Course;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Entity
@Table(name = "collection_courses")
public class CollectionCourse {

  @EmbeddedId @Builder.Default private CollectionCourseId id = new CollectionCourseId();

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @MapsId("collectionId")
  @JoinColumn(name = "collection_id", nullable = false)
  private Collection collection;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "linked_course_offering_id")
  private Course course;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_template_id", nullable = false)
  private com.gii.common.entity.course.CourseTemplate template;

  public com.gii.common.entity.course.CourseTemplate getTemplate() {
    return template == null && course != null ? course.getTemplate() : template;
  }

  @jakarta.persistence.PrePersist
  private void initializeMembership() {
    if (template == null && course != null) {
      template = course.getTemplate();
    }
    if (id == null) {
      id = new CollectionCourseId();
    }
    if (id.getCourseOfferingId() == null) {
      id.setCourseOfferingId(course == null ? template.getId() : course.getId());
    }
  }

  @Column(name = "position", nullable = false)
  private Integer position;

  @Column(name = "curriculum_semester", nullable = false)
  @Builder.Default
  private Integer curriculumSemester = 1;

  @Column(name = "is_mandatory", nullable = false)
  @Builder.Default
  private Boolean isMandatory = true;

  /**
   * Free-text curriculum grouping shown on the program details page (e.g. "Term 1: Foundations").
   */
  @Column(name = "term_label")
  private String termLabel;
}
