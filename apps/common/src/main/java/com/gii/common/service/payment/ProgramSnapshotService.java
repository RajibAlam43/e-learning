package com.gii.common.service.payment;

import com.gii.common.dto.academic.ProgramSnapshot;
import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ProgramSnapshotService {
  private static final BigDecimal HALF_CREDIT_UNIT = BigDecimal.valueOf(2);

  public static BigDecimal courseCredits(
      com.gii.common.entity.collection.CollectionEnrollment enrollment,
      com.gii.common.entity.course.Course course) {
    var snapshot = enrollment.getProgramSnapshot();
    return snapshot == null
        ? course.getCredits()
        : snapshot.courses().stream()
            .filter(c -> c.courseTemplateId().equals(course.getTemplate().getId()))
            .map(ProgramSnapshot.CourseRequirement::credits)
            .findFirst()
            .orElse(course.getCredits());
  }

  public static java.time.Instant expiresAt(com.gii.common.entity.order.OrderItem item) {
    var snapshot = item.getProgramSnapshot();
    if (snapshot == null || !snapshot.creditBased()) {
      return null;
    }
    var paidAt = item.getOrder().getPaidAt();
    if (paidAt == null) {
      throw new EnrollmentPolicyViolationException("Program payment confirmation time is required");
    }
    return paidAt
        .atZone(java.time.ZoneOffset.UTC)
        .plusMonths(snapshot.accessDurationMonths())
        .toInstant();
  }

  public ProgramSnapshot capture(Collection collection, List<CollectionCourse> courses) {
    return new ProgramSnapshot(
        collection.getType(),
        collection.getRequiredCredits(),
        collection.getElectiveCreditLimit(),
        collection.getExpectedDurationMonths(),
        collection.isCreditBased()
            ? (collection.getAccessDurationMonths() == null
                ? collection.getExpectedDurationMonths() + 24
                : collection.getAccessDurationMonths())
            : null,
        courses.stream()
            .sorted(Comparator.comparing(CollectionCourse::getPosition))
            .map(row -> {
              var c = row.getCourse();
              var t = row.getTemplate();
              return new ProgramSnapshot.CourseRequirement(
                  c == null ? t.getId() : c.getId(),
                  t.getId(),
                  t.getTitleEn() != null && !t.getTitleEn().isBlank()
                      ? t.getTitleEn()
                      : t.getTitle(),
                  t.getCredits(),
                  !Boolean.FALSE.equals(row.getIsMandatory()),
                  row.getPosition());
            })
            .toList());
  }

  public void validate(ProgramSnapshot snapshot) {
    if (!snapshot.creditBased()) {
      return;
    }
    if (snapshot.courses().isEmpty()) {
      throw new EnrollmentPolicyViolationException("Add at least one course to the program");
    }
    long distinct =
        snapshot.courses().stream()
            .map(ProgramSnapshot.CourseRequirement::courseTemplateId)
            .distinct()
            .count();
    if (distinct != snapshot.courses().size()) {
      throw new EnrollmentPolicyViolationException(
          "Include each course curriculum only once; cohorts share one credit identity");
    }
    BigDecimal mandatory =
        snapshot.courses().stream()
            .filter(ProgramSnapshot.CourseRequirement::mandatory)
            .map(ProgramSnapshot.CourseRequirement::credits)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal requiredCredits = BigDecimal.valueOf(snapshot.requiredCredits());
    if (requiredCredits.compareTo(mandatory) < 0) {
      throw new EnrollmentPolicyViolationException(
          "Required credits cannot be less than the mandatory course credits");
    }
    int cap = snapshot.electiveCreditLimit();
    if (cap < 0 || cap > 100000) {
      throw new EnrollmentPolicyViolationException(
          "Elective allowance must be between 0 and 100000");
    }
    // A new student must be able to select whole courses within the allowance. Course
    // credits can be half-integer, so the reachability bitmask works in half-credit
    // units (each unit = 0.5 credits) rather than whole credits.
    int capUnits = cap * 2;
    BigInteger reachable = BigInteger.ONE;
    BigInteger mask = BigInteger.ONE.shiftLeft(capUnits + 1).subtract(BigInteger.ONE);
    for (var c : snapshot.courses()) {
      int creditUnits = c.credits().multiply(HALF_CREDIT_UNIT).intValueExact();
      if (!c.mandatory() && creditUnits <= capUnits) {
        reachable = reachable.or(reachable.shiftLeft(creditUnits)).and(mask);
      }
    }
    int neededUnits =
        requiredCredits.subtract(mandatory).multiply(HALF_CREDIT_UNIT).intValueExact();
    if (reachable.shiftRight(neededUnits).signum() == 0) {
      throw new EnrollmentPolicyViolationException(
          "Required credits cannot be reached within the elective credit allowance");
    }
  }
}
