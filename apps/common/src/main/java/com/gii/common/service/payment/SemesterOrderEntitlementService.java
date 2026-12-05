package com.gii.common.service.payment;

import com.gii.common.entity.academic.SemesterEnrollment;
import com.gii.common.entity.order.Order;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SemesterOrderEntitlementService {
  private final SemesterEnrollmentRepository enrollments;
  private final SemesterSelectionEnrollmentService selections;
  private final com.gii.common.repository.academic.SemesterCourseRegistrationRepository
      registrations;

  public void grant(Order order, OrderItem item, Instant now) {
    var existing =
        enrollments.findForUpdate(order.getUser().getId(), item.getSemester().getId()).orElse(null);
    if (existing != null
        && (existing.isActive() || existing.getSourceOrderItem().getId().equals(item.getId()))) {
      return;
    }
    if (existing == null) {
      existing =
          SemesterEnrollment.builder().user(order.getUser()).semester(item.getSemester()).build();
    }
    // A replacement purchase starts a fresh allowance; refunded selections stay in history.
    if (existing.getId() != null) {
      for (var selection :
          registrations.findBySemesterEnrollmentIdAndStatus(
              existing.getId(), com.gii.common.enums.ProgramRegistrationStatus.ACTIVE)) {
        selection.setStatus(com.gii.common.enums.ProgramRegistrationStatus.WITHDRAWN);
        selection.setWithdrawnAt(now);
        selection.setWithdrawnBy(order.getUser().getId());
        selection.setWithdrawalReason("Previous semester enrollment was replaced after refund");
        registrations.save(selection);
      }
    }
    existing.setStatus(EnrollmentStatus.ACTIVE);
    existing.setSourceOrderItem(item);
    existing.setCreditLimit(item.getSemesterCreditLimit());
    existing.setEnrolledAt(order.getPaidAt() == null ? now : order.getPaidAt());
    existing.setRevokedAt(null);
    enrollments.saveAndFlush(existing);
    if (item.getSemesterCourseIds() != null && !item.getSemesterCourseIds().isEmpty()) {
      selections.applyPurchased(existing, item.getSemesterCourseIds());
    }
  }

  public void revoke(Order order, Instant now) {
    for (var enrollment : enrollments.findBySourceOrderItemOrderId(order.getId())) {
      enrollment.setStatus(EnrollmentStatus.REFUNDED);
      enrollment.setRevokedAt(now);
      enrollments.save(enrollment);
    }
  }
}
