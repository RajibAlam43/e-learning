package com.gii.api.service.payment;

import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.order.OrderItemRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ProgramUpgradeDiscountService {
  private final OrderItemRepository orders;
  private final EnrollmentRepository enrollments;
  private final com.gii.common.service.payment.CoursePrerequisiteEligibilityService earnedCredits;

  public BigDecimal calculate(Collection program, List<CollectionCourse> curriculum, UUID userId) {
    if (userId == null || !program.isCreditBased() || program.getRequiredCredits() <= 0) {
      return BigDecimal.ZERO;
    }
    var paid = new HashMap<UUID, BigDecimal>();
    for (var item : orders.findPaidStandaloneCourses(userId)) {
      var enrollment =
          enrollments.findByUserIdAndCourseId(userId, item.getCourse().getId()).orElse(null);
      boolean usable =
          enrollment != null
              && enrollment.getStatus() == EnrollmentStatus.ACTIVE
              && ((enrollment.getCompletedAt() != null
                      && earnedCredits.hasCredit(userId, item.getCourse().getTemplate().getId()))
                  || enrollment.getExpiresAt() == null
                  || enrollment.getExpiresAt().isAfter(Instant.now()));
      var amount = item.getPriceBdt().subtract(item.getDiscountBdt()).max(BigDecimal.ZERO);
      if (usable && amount.signum() > 0) {
        paid.merge(item.getCourse().getTemplate().getId(), amount, BigDecimal::max);
      }
    }
    BigDecimal credits = BigDecimal.ZERO;
    BigDecimal actualPaid = BigDecimal.ZERO;
    BigDecimal elective = BigDecimal.valueOf(program.getElectiveCreditLimit());
    var seen = new java.util.HashSet<UUID>();
    for (var row :
        curriculum.stream()
            .sorted(
                java.util.Comparator.comparing(
                        (CollectionCourse c) -> Boolean.FALSE.equals(c.getIsMandatory()))
                    .thenComparing(CollectionCourse::getPosition))
            .toList()) {
      UUID template = row.getTemplate().getId();
      if (!seen.add(template) || !paid.containsKey(template)) {
        continue;
      }
      BigDecimal count = row.getTemplate().getCredits();
      if (Boolean.FALSE.equals(row.getIsMandatory())) {
        if (count.compareTo(elective) > 0) {
          continue;
        }
        elective = elective.subtract(count);
      }
      credits = credits.add(count);
      actualPaid = actualPaid.add(paid.get(template));
    }
    return program
        .getPriceBdt()
        .multiply(credits)
        .divide(BigDecimal.valueOf(program.getRequiredCredits()), 2, RoundingMode.HALF_UP)
        .min(actualPaid)
        .min(program.getPriceBdt())
        .max(BigDecimal.ZERO);
  }
}
