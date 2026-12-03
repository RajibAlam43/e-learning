package com.gii.common.entity.academic;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gii.common.entity.common.BaseUuidEntity;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.entity.user.User;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.OrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "semester_enrollments")
public class SemesterEnrollment extends BaseUuidEntity {
  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "semester_id", nullable = false)
  private Semester semester;

  @JsonIgnore
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "source_order_item_id", nullable = false)
  private OrderItem sourceOrderItem;

  @Column(nullable = false, precision = 4, scale = 1)
  private java.math.BigDecimal creditLimit;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private EnrollmentStatus status;

  @Column(nullable = false)
  private Instant enrolledAt;

  private Instant revokedAt;

  public boolean isActive() {
    return status == EnrollmentStatus.ACTIVE
        && sourceOrderItem.getOrder().getStatus() == OrderStatus.PAID;
  }
}
