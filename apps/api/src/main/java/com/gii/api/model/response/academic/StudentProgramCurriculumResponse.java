package com.gii.api.model.response.academic;

import com.gii.common.dto.academic.ProgramSnapshot;
import com.gii.common.enums.PublishStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StudentProgramCurriculumResponse(
    ProgramSnapshot graduationRequirements,
    ProgramCreditProgressResponse creditProgress,
    Instant expiresAt,
    boolean accessActive,
    ProgramAllowanceResponse electiveAllowance,
    List<AvailableProgramCourse> availableCourses,
    boolean programPurchased) {
  public StudentProgramCurriculumResponse(
      ProgramSnapshot graduationRequirements,
      ProgramCreditProgressResponse creditProgress,
      Instant expiresAt,
      boolean accessActive,
      ProgramAllowanceResponse electiveAllowance,
      List<AvailableProgramCourse> availableCourses) {
    this(
        graduationRequirements,
        creditProgress,
        expiresAt,
        accessActive,
        electiveAllowance,
        availableCourses,
        true);
  }

  public record AvailableProgramCourse(
      UUID courseId,
      UUID courseTemplateId,
      String title,
      String slug,
      BigDecimal credits,
      PublishStatus status,
      boolean mandatoryForGraduation,
      boolean enrolled,
      BigDecimal earnedCredits,
      ProgramRegistrationResponse registration,
      List<ProgramOfferingResponse> offerings,
      boolean completed) {}
}
