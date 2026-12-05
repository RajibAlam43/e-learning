package com.gii.api.service.academic;

import com.gii.api.model.response.academic.ProgramAllowanceResponse;
import com.gii.common.entity.academic.ProgramCourseRegistration;
import com.gii.common.entity.collection.CollectionEnrollment;
import com.gii.common.repository.academic.AcademicAchievementRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProgramRegistrationAllowanceService {
  private final AcademicAchievementRepository achievements;
  private final CollectionCourseRepository courses;
  private final com.gii.common.repository.order.OrderItemRepository orderItems;

  public ProgramAllowanceResponse get(
      CollectionEnrollment program, List<ProgramCourseRegistration> active) {
    var snapshot = program.getProgramSnapshot();
    if (snapshot == null || !snapshot.creditBased()) {
      return new ProgramAllowanceResponse(null, BigDecimal.ZERO, null);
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
    courses
        .findByCollection_IdOrderByPositionAsc(program.getCollection().getId())
        .forEach(c -> eligible.add(c.getTemplate().getId()));
    var used = new HashMap<UUID, BigDecimal>();
    for (var r : active) {
      eligible.add(r.getCourseTemplateId());
      if (!r.isMandatory()) {
        used.put(r.getCourseTemplateId(), r.getCredits());
      }
    }
    // A reused achievement and its selected course occupy one allowance slot, not two.
    for (var a : achievements.findByUserIdOrderByAchievedAtDesc(program.getUser().getId())) {
      if (eligible.contains(a.getCourseTemplateId())
          && !mandatory.contains(a.getCourseTemplateId())) {
        used.putIfAbsent(a.getCourseTemplateId(), a.getCredits());
      }
    }
    for (var item :
        orderItems.findPendingCoverage(
            program.getUser().getId(), java.time.Instant.now().minusSeconds(1800))) {
      if (item.getCoverageProgramEnrollment() != null
          && item.getCoverageProgramEnrollment().getId().equals(program.getId())
          && !mandatory.contains(item.getCourse().getTemplate().getId())) {
        used.putIfAbsent(item.getCourse().getTemplate().getId(), item.getCoverageCredits());
      }
    }
    BigDecimal count = used.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal limit = BigDecimal.valueOf(snapshot.electiveCreditLimit());
    return new ProgramAllowanceResponse(
        snapshot.electiveCreditLimit(),
        count.min(limit),
        limit.subtract(count).max(BigDecimal.ZERO));
  }
}
