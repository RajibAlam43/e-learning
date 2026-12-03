package com.gii.common.repository.academic;

import com.gii.common.entity.academic.SemesterEnrollment;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterEnrollmentRepository extends JpaRepository<SemesterEnrollment, UUID> {
  Optional<SemesterEnrollment> findByUserIdAndSemesterId(UUID userId, UUID semesterId);

  List<SemesterEnrollment> findByUserIdOrderByCreatedAtDesc(UUID userId);

  List<SemesterEnrollment> findBySourceOrderItemOrderId(UUID orderId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from SemesterEnrollment e where e.user.id=:userId and e.semester.id=:semesterId")
  Optional<SemesterEnrollment> findForUpdate(
      @Param("userId") UUID userId, @Param("semesterId") UUID semesterId);
}
