package com.gii.common.repository.academic;

import com.gii.common.entity.academic.SemesterCourseRegistration;
import com.gii.common.enums.ProgramRegistrationStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SemesterCourseRegistrationRepository
    extends JpaRepository<SemesterCourseRegistration, UUID> {
  List<SemesterCourseRegistration> findBySemesterEnrollmentIdAndStatus(
      UUID id, ProgramRegistrationStatus status);

  List<SemesterCourseRegistration> findBySemesterEnrollmentIdOrderByCreatedAtDesc(UUID id);

  List<SemesterCourseRegistration> findByEnrollmentIdAndStatus(
      UUID id, ProgramRegistrationStatus status);

  @Query(
      "select r from SemesterCourseRegistration r join fetch r.semesterEnrollment p"
          + " join fetch r.enrollment e where p.user.id=:userId order by r.createdAt desc")
  List<SemesterCourseRegistration> findByUser(@Param("userId") UUID userId);
}
