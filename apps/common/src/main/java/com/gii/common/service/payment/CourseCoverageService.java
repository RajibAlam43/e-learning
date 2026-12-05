package com.gii.common.service.payment;

import com.gii.common.entity.academic.ProgramCourseRegistration;
import com.gii.common.entity.collection.CollectionEnrollment;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.ProgramRegistrationStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.AcademicAchievementRepository;
import com.gii.common.repository.academic.ProgramCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionEnrollmentRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.order.OrderItemCourseRepository;
import com.gii.common.repository.order.OrderItemRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Funding allocation never creates a paid program entitlement. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CourseCoverageService {
  private final CollectionEnrollmentRepository programs;
  private final CollectionCourseRepository curriculum;
  private final OrderItemCourseRepository snapshots;
  private final ProgramCourseRegistrationRepository programRegistrations;
  private final AcademicAchievementRepository achievements;
  private final SemesterEnrollmentRepository passes;
  private final SemesterCourseRegistrationRepository semesterRegistrations;
  private final OrderItemRepository items;
  private final EnrollmentRepository enrollments;
  private final CourseEnrollmentPolicyService policy;
  private final SemesterEnrollmentPolicyService semesterPolicy;
  private final SemesterSelectionEnrollmentService semesterSelections;
  private final ProgramCourseAccessService access;

  public record Coverage(
      String type,
      UUID enrollmentId,
      UUID sourceId,
      String name,
      String nameEn,
      String programType,
      BigDecimal credits) {
    public boolean covered() {
      return type.equals("PROGRAM") || type.equals("SEMESTER");
    }
  }

  private record Requirement(boolean mandatory, BigDecimal credits) {}

  public Map<UUID, Coverage> plan(UUID userId, List<Course> courses, UUID excludedOrderId) {
    var now = Instant.now();
    var availablePrograms =
        programs.findByUserIdAndStatus(userId, EnrollmentStatus.ACTIVE).stream()
            .filter(p -> active(p, now))
            .sorted(
                Comparator.comparing(CollectionEnrollment::getEnrolledAt)
                    .thenComparing(CollectionEnrollment::getId))
            .toList();
    var availablePasses =
        passes.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .filter(p -> p.isActive())
            .filter(p -> {
              try {
                semesterPolicy.validateRegistration(p.getSemester(), now);
                return true;
              } catch (EnrollmentPolicyViolationException e) {
                return false;
              }
            })
            .sorted(Comparator.comparing(p -> p.getSemester().getStartsAt()))
            .toList();
    var pending =
        items.findPendingCoverage(userId, now.minusSeconds(1800)).stream()
            .filter(i -> !i.getOrder().getId().equals(excludedOrderId))
            .toList();
    var programRemaining = new HashMap<UUID, BigDecimal>();
    for (var program : availablePrograms) {
      var remaining = remaining(program);
      if (remaining != null) {
        for (var line : pending) {
          if (line.getCoverageProgramEnrollment() != null
              && line.getCoverageProgramEnrollment().getId().equals(program.getId())) {
            var req = requirement(program, line.getCourse());
            if (req != null && !req.mandatory()) {
              remaining = remaining.subtract(line.getCoverageCredits());
            }
          }
        }
        programRemaining.put(program.getId(), remaining.max(BigDecimal.ZERO));
      }
    }
    var passRemaining = new HashMap<UUID, BigDecimal>();
    for (var pass : availablePasses) {
      var used =
          semesterRegistrations
              .findBySemesterEnrollmentIdAndStatus(pass.getId(), ProgramRegistrationStatus.ACTIVE)
              .stream()
              .map(r -> r.getCredits())
              .reduce(BigDecimal.ZERO, BigDecimal::add);
      for (var line : pending) {
        if (line.getCoverageSemesterEnrollment() != null
            && line.getCoverageSemesterEnrollment().getId().equals(pass.getId())) {
          used = used.add(line.getCoverageCredits());
        }
      }
      passRemaining.put(pass.getId(), pass.getCreditLimit().subtract(used).max(BigDecimal.ZERO));
    }
    var result = new LinkedHashMap<UUID, Coverage>();
    var awarded =
        achievements.findByUserIdOrderByAchievedAtDesc(userId).stream()
            .map(a -> a.getCourseTemplateId())
            .collect(java.util.stream.Collectors.toSet());
    for (var course : courses) {
      Coverage coverage =
          new Coverage(
              Boolean.TRUE.equals(course.getIsFree()) || course.getPriceBdt().signum() == 0
                  ? "FREE"
                  : "PAYMENT",
              null,
              null,
              null,
              null,
              null,
              course.getCredits());
      if (coverage.type().equals("FREE")) {
        result.put(course.getId(), coverage);
        continue;
      }
      for (var program : availablePrograms) {
        var req = requirement(program, course);
        if (req == null || awarded.contains(course.getTemplate().getId())) {
          continue;
        }
        if (programRegistrations
            .findByProgramEnrollmentIdAndStatus(program.getId(), ProgramRegistrationStatus.ACTIVE)
            .stream()
            .anyMatch(r -> r.getCourseTemplateId().equals(course.getTemplate().getId()))) {
          continue;
        }
        var remaining = programRemaining.get(program.getId());
        if (!req.mandatory() && remaining != null && remaining.compareTo(req.credits()) < 0) {
          continue;
        }
        if (!req.mandatory() && remaining != null) {
          programRemaining.put(program.getId(), remaining.subtract(req.credits()));
        }
        var p = program.getCollection();
        coverage =
            new Coverage(
                "PROGRAM",
                program.getId(),
                p.getId(),
                p.getTitle(),
                p.getTitleEn(),
                p.getType().name(),
                req.credits());
        break;
      }
      if (!coverage.covered()) {
        for (var pass : availablePasses) {
          if (course.getStudyMode() != StudyMode.SELF_PACED
              && (course.getSemester() == null
                  || !course.getSemester().getId().equals(pass.getSemester().getId()))) {
            continue;
          }
          if (semesterRegistrations
              .findBySemesterEnrollmentIdAndStatus(pass.getId(), ProgramRegistrationStatus.ACTIVE)
              .stream()
              .anyMatch(r -> r.getCourseTemplateId().equals(course.getTemplate().getId()))) {
            continue;
          }
          var remaining = passRemaining.get(pass.getId());
          if (remaining.compareTo(course.getCredits()) < 0) {
            continue;
          }
          var funded = course.getCredits();
          passRemaining.put(pass.getId(), remaining.subtract(funded));
          coverage =
              new Coverage(
                  "SEMESTER",
                  pass.getId(),
                  pass.getSemester().getId(),
                  pass.getSemester().getName(),
                  pass.getSemester().getName(),
                  null,
                  funded);
          break;
        }
      }
      result.put(course.getId(), coverage);
    }
    return result;
  }

  public static BigDecimal originalPrice(Course course) {
    return Boolean.TRUE.equals(course.getIsFree()) ? BigDecimal.ZERO : course.getPriceBdt();
  }

  public static BigDecimal discount(Course course, Coverage source) {
    return source != null && source.covered() ? originalPrice(course) : BigDecimal.ZERO;
  }

  public boolean hasPaidProgram(UUID userId) {
    return programs.findByUserIdAndStatus(userId, EnrollmentStatus.ACTIVE).stream()
        .anyMatch(p -> active(p, Instant.now()));
  }

  public static boolean active(CollectionEnrollment p, Instant now) {
    return p.getStatus() == EnrollmentStatus.ACTIVE
        && (p.getExpiresAt() == null || p.getExpiresAt().isAfter(now))
        && (p.getSourceOrderItem() == null
            || p.getSourceOrderItem().getOrder().getStatus()
                == com.gii.common.enums.OrderStatus.PAID);
  }

  private Requirement requirement(CollectionEnrollment p, Course c) {
    var snapshot = p.getProgramSnapshot();
    if (snapshot != null) {
      var original =
          snapshot.courses().stream()
              .filter(r -> r.courseTemplateId().equals(c.getTemplate().getId()))
              .findFirst()
              .orElse(null);
      if (original != null) {
        return new Requirement(original.mandatory(), original.credits());
      }
    } else if (p.getSourceOrderItem() != null) {
      var original =
          snapshots.findByOrderItemIdOrderByPositionAsc(p.getSourceOrderItem().getId()).stream()
              .filter(r -> r.getCourse().getTemplate().getId().equals(c.getTemplate().getId()))
              .findFirst()
              .orElse(null);
      if (original != null) {
        return new Requirement(!Boolean.FALSE.equals(original.getIsMandatory()), c.getCredits());
      }
    }
    return curriculum.findByCollection_IdOrderByPositionAsc(p.getCollection().getId()).stream()
        .filter(r -> r.getTemplate().getId().equals(c.getTemplate().getId()))
        .findFirst()
        .map(r ->
            new Requirement(
                snapshot == null && !Boolean.FALSE.equals(r.getIsMandatory()), c.getCredits()))
        .orElse(null);
  }

  private BigDecimal remaining(CollectionEnrollment p) {
    var snapshot = p.getProgramSnapshot();
    if (snapshot == null || !snapshot.creditBased()) {
      return null;
    }
    var mandatory = new HashSet<UUID>();
    var eligible = new HashSet<UUID>();
    snapshot
        .courses()
        .forEach(c -> {
          eligible.add(c.courseTemplateId());
          if (c.mandatory()) {
            mandatory.add(c.courseTemplateId());
          }
        });
    curriculum
        .findByCollection_IdOrderByPositionAsc(p.getCollection().getId())
        .forEach(c -> eligible.add(c.getTemplate().getId()));
    var used = new HashMap<UUID, BigDecimal>();
    programRegistrations
        .findByProgramEnrollmentIdAndStatus(p.getId(), ProgramRegistrationStatus.ACTIVE)
        .forEach(r -> {
          if (!r.isMandatory()) {
            used.put(r.getCourseTemplateId(), r.getCredits());
          }
        });
    achievements
        .findByUserIdOrderByAchievedAtDesc(p.getUser().getId())
        .forEach(a -> {
          if (eligible.contains(a.getCourseTemplateId())
              && !mandatory.contains(a.getCourseTemplateId())) {
            used.putIfAbsent(a.getCourseTemplateId(), a.getCredits());
          }
        });
    return BigDecimal.valueOf(snapshot.electiveCreditLimit())
        .subtract(used.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add))
        .max(BigDecimal.ZERO);
  }

  @Transactional
  public void grant(OrderItem item, Instant now) {
    var course = item.getCourse();
    UUID userId = item.getOrder().getUser().getId();
    if (item.getCoverageSemesterEnrollment() != null) {
      var pass =
          passes
              .findForUpdate(userId, item.getCoverageSemesterEnrollment().getSemester().getId())
              .orElseThrow();
      semesterSelections.applyCovered(pass, List.of(course.getId()), item.getOrder());
      return;
    }
    var reference = item.getCoverageProgramEnrollment();
    var program =
        programs
            .findByUserIdAndCollectionIdForUpdate(userId, reference.getCollection().getId())
            .orElseThrow();
    if (!active(program, now)) {
      throw new EnrollmentPolicyViolationException(
          "The program covering this course is no longer active");
    }
    var current =
        programRegistrations.findByProgramEnrollmentIdAndStatus(
            program.getId(), ProgramRegistrationStatus.ACTIVE);
    var existing =
        current.stream()
            .filter(r -> r.getCourseTemplateId().equals(course.getTemplate().getId()))
            .findFirst()
            .orElse(null);
    if (existing != null) {
      if (!existing.getCourseId().equals(course.getId())) {
        throw new EnrollmentPolicyViolationException(
            "Another offering is already registered for this course");
      }
      return;
    }
    var req = requirement(program, course);
    if (req == null) {
      throw new EnrollmentPolicyViolationException(
          "This course is no longer covered by the program");
    }
    var budget = remaining(program);
    if (!req.mandatory() && budget != null && budget.compareTo(item.getCoverageCredits()) < 0) {
      throw new EnrollmentPolicyViolationException("Program elective allowance has been used");
    }
    policy.validateActivation(
        course, userId, item.getOrder().getId(), item.getOrder().getCreatedAt(), now);
    var enrollment =
        enrollments.findByUserIdAndCourseIdForUpdate(userId, course.getId()).orElse(null);
    if (enrollment == null) {
      enrollment =
          enrollments.saveAndFlush(
              Enrollment.builder()
                  .user(program.getUser())
                  .course(course)
                  .status(EnrollmentStatus.REVOKED)
                  .enrolledAt(now)
                  .sourceCollection(program.getCollection())
                  .build());
    }
    access.prepare(enrollment, now);
    programRegistrations.saveAndFlush(
        ProgramCourseRegistration.builder()
            .programEnrollment(program)
            .courseTemplateId(course.getTemplate().getId())
            .courseId(course.getId())
            .credits(item.getCoverageCredits())
            .mandatory(req.mandatory())
            .enrollment(enrollment)
            .status(ProgramRegistrationStatus.ACTIVE)
            .accessExpiresAt(
                ProgramCourseAccessService.earlier(
                    program.getExpiresAt(), policy.calculateExpiry(course, now)))
            .build());
    access.refresh(enrollment, now);
  }
}
