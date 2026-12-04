package com.gii.common.entity.course;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gii.common.entity.common.BaseUuidEntity;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.ReleaseType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(
    name = "course_sections",
    uniqueConstraints = {
      @UniqueConstraint(
          name = "uk_course_sections_offering_position",
          columnNames = {"course_offering_id", "position"}),
      @UniqueConstraint(
          name = "uk_course_sections_offering_slug",
          columnNames = {"course_offering_id", "slug"})
    })
public class CourseSection extends BaseUuidEntity {

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = true)
  @JoinColumn(name = "course_offering_id")
  private Course course;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_template_id", nullable = false)
  private CourseTemplate template;

  @jakarta.persistence.PrePersist
  void initializeTemplate() {
    if (course != null) {
      template = course.getTemplate();
    }
  }

  @Column(name = "title", nullable = false)
  private String title;

  @Column(name = "title_en")
  private String titleEn;

  @Column(name = "slug", nullable = false)
  private String slug;

  @Column(name = "position", nullable = false)
  private Integer position;

  @Column(name = "description")
  private String description;

  @Column(name = "description_en")
  private String descriptionEn;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 30)
  @Builder.Default
  private PublishStatus status = PublishStatus.DRAFT;

  @Column(name = "published_at")
  private Instant publishedAt;

  /** Management scope; blueprint sections never belong to an enrollable offering. */
  @JsonIgnore
  public java.util.UUID getOwnerId() {
    return course == null ? template.getId() : course.getId();
  }

  // Drip Content Fields
  @Column(name = "is_mandatory", nullable = false)
  @Builder.Default
  private Boolean isMandatory = true;

  @Column(name = "is_free", nullable = false)
  @Builder.Default
  private Boolean isFree = false;

  @Enumerated(EnumType.STRING)
  @Column(name = "release_type", nullable = false, length = 30)
  @Builder.Default
  private ReleaseType releaseType = ReleaseType.IMMEDIATE;

  @Column(name = "release_at")
  private Instant releaseAt;

  @Column(name = "unlock_after_days")
  private Integer unlockAfterDays;
}
