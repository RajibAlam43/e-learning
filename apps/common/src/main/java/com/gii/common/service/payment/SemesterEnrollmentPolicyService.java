package com.gii.common.service.payment;

import com.gii.common.entity.academic.Semester;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class SemesterEnrollmentPolicyService {
  public void validatePurchase(Semester semester, Instant at) {
    if (!semester.isEnrollmentEnabled() || semester.getEnrollmentPriceBdt() == null) {
      throw new EnrollmentPolicyViolationException("Semester enrollment is not available");
    }
    validateRegistration(semester, at);
  }

  public void validateRegistration(Semester semester, Instant at) {
    if (at.isBefore(semester.getRegistrationStartsAt())) {
      throw new EnrollmentPolicyViolationException("Semester registration has not opened");
    }
    if (!at.isBefore(semester.getRegistrationEndsAt()) || !at.isBefore(semester.getEndsAt())) {
      throw new EnrollmentPolicyViolationException("Semester registration has closed");
    }
  }
}
