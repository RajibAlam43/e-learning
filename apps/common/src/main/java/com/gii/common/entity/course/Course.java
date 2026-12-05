package com.gii.common.entity.course;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gii.common.entity.academic.Semester;
import com.gii.common.entity.common.BaseUuidEntity;
import com.gii.common.entity.user.User;
import com.gii.common.enums.CourseLanguage;
import com.gii.common.enums.CourseLevel;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A concrete, purchasable delivery of a course template. Public APIs intentionally expose this
 * entity as a course and expose its UUID as {@code courseId}.
 */
@SuperBuilder
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "course_offerings")
public class Course extends BaseUuidEntity {

  @JsonIgnore
  @ManyToOne(fetch = FetchType.EAGER)
  @JoinColumn(name = "semester_id")
  private Semester semester;

  public BigDecimal getCredits() {
    return template.getCredits();
  }

  public void setCredits(BigDecimal value) {
    template.setCredits(value);
  }

  @JsonIgnore
  @ManyToOne(
      fetch = FetchType.EAGER,
      optional = false,
      cascade = {CascadeType.PERSIST, CascadeType.MERGE})
  @JoinColumn(name = "course_template_id")
  private CourseTemplate template;

  @Column(name = "slug", nullable = false, unique = true)
  private String slug;

  @Column(name = "name")
  private String name;

  @Column(name = "price_bdt", nullable = false)
  @Builder.Default
  private BigDecimal priceBdt = BigDecimal.ZERO;

  @Enumerated(EnumType.STRING)
  @Column(name = "study_mode", nullable = false, length = 30)
  @Builder.Default
  private StudyMode studyMode = StudyMode.COHORT_BASED;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 30)
  @Builder.Default
  private PublishStatus status = PublishStatus.DRAFT;

  @Column(name = "published_at")
  private Instant publishedAt;

  @Column(name = "is_featured", nullable = false)
  @Builder.Default
  private Boolean isFeatured = false;

  @Column(name = "featured_position")
  private Integer featuredPosition;

  @Column(name = "featured_at")
  private Instant featuredAt;

  @Column(name = "is_free", nullable = false)
  @Builder.Default
  private Boolean isFree = false;

  @Column(name = "timezone", length = 80)
  private String timezone;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "weekly_timetable", columnDefinition = "jsonb", nullable = false)
  @Builder.Default
  private List<com.gii.common.dto.course.WeeklyClassTime> weeklyTimetable = List.of();

  @Column(name = "enrollment_starts_at")
  private Instant enrollmentStartsAt;

  @Column(name = "enrollment_ends_at")
  private Instant enrollmentEndsAt;

  @Column(name = "starts_at")
  private Instant startsAt;

  @Column(name = "ends_at")
  private Instant endsAt;

  @Column(name = "capacity")
  private Integer capacity;

  @Column(name = "access_duration_days")
  private Integer accessDurationDays;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "created_by", nullable = false)
  private User createdBy;

  @Column(name = "title", nullable = false)
  private String title;

  @Column(name = "title_en")
  private String titleEn;

  @Column(name = "thumbnail_object_key")
  private String thumbnailObjectKey;

  @Column(name = "youtube_video_id", length = 11)
  private String youtubeVideoId;

  @Column(name = "short_description")
  private String shortDescription;

  @Column(name = "short_description_en")
  private String shortDescriptionEn;

  @Column(name = "description")
  private String description;

  @Column(name = "description_en")
  private String descriptionEn;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "highlights", columnDefinition = "jsonb")
  private List<String> highlights;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "highlights_en", columnDefinition = "jsonb")
  private List<String> highlightsEn;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "course_outcomes", columnDefinition = "jsonb")
  private List<String> courseOutcomes;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "course_outcomes_en", columnDefinition = "jsonb")
  private List<String> courseOutcomesEn;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "requirements", columnDefinition = "jsonb")
  private List<String> requirements;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "requirements_en", columnDefinition = "jsonb")
  private List<String> requirementsEn;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "prerequisites", columnDefinition = "jsonb")
  private List<String> prerequisites;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "prerequisites_en", columnDefinition = "jsonb")
  private List<String> prerequisitesEn;

  @Enumerated(EnumType.STRING)
  @Column(name = "level", nullable = false, length = 30)
  @Builder.Default
  private CourseLevel level = CourseLevel.BEGINNER;

  @Enumerated(EnumType.STRING)
  @Column(name = "language", nullable = false, length = 20)
  @Builder.Default
  private CourseLanguage language = CourseLanguage.BN;

  @Column(name = "lesson_count", nullable = false)
  @Builder.Default
  private Integer lessonCount = 0;

  @Column(name = "video_count", nullable = false)
  @Builder.Default
  private Integer videoCount = 0;

  @Column(name = "live_session_count", nullable = false)
  @Builder.Default
  private Integer liveSessionCount = 0;

  @Column(name = "quiz_count", nullable = false)
  @Builder.Default
  private Integer quizCount = 0;

  @Column(name = "recorded_hours_count", nullable = false)
  @Builder.Default
  private Integer recordedHoursCount = 0;

  @JsonIgnore
  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "preview_lesson_id")
  private Lesson previewLesson;

  @Column(name = "estimated_duration_minutes")
  private Integer estimatedDurationMinutes;

  @Column(name = "target_audience", columnDefinition = "text")
  private String targetAudience;

  @Column(name = "target_audience_en", columnDefinition = "text")
  private String targetAudienceEn;

  /** Copy editable teaching details once when an offering is created. */
  @PrePersist
  public void initializeFromBlueprint() {
    if (title == null && template != null) {
      this.title = template.getTitle();
      this.titleEn = template.getTitleEn();
      this.thumbnailObjectKey = template.getThumbnailObjectKey();
      this.youtubeVideoId = template.getYoutubeVideoId();
      this.shortDescription = template.getShortDescription();
      this.shortDescriptionEn = template.getShortDescriptionEn();
      this.description = template.getDescription();
      this.descriptionEn = template.getDescriptionEn();
      this.highlights = template.getHighlights();
      this.highlightsEn = template.getHighlightsEn();
      this.courseOutcomes = template.getCourseOutcomes();
      this.courseOutcomesEn = template.getCourseOutcomesEn();
      this.requirements = template.getRequirements();
      this.requirementsEn = template.getRequirementsEn();
      this.prerequisites = template.getPrerequisites();
      this.prerequisitesEn = template.getPrerequisitesEn();
      this.level = template.getLevel();
      this.language = template.getLanguage();
      this.lessonCount = template.getLessonCount();
      this.videoCount = template.getVideoCount();
      this.liveSessionCount = template.getLiveSessionCount();
      this.quizCount = template.getQuizCount();
      this.recordedHoursCount = template.getRecordedHoursCount();
      this.estimatedDurationMinutes = template.getEstimatedDurationMinutes();
      this.targetAudience = template.getTargetAudience();
      this.targetAudienceEn = template.getTargetAudienceEn();
    }
  }
}
