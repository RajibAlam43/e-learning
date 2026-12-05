package com.gii.common.entity.user;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gii.common.entity.common.BaseUuidEntity;
import com.gii.common.enums.UserStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@SuperBuilder
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "users")
public class User extends BaseUuidEntity {

  @Column(name = "student_code", unique = true, length = 50)
  private String studentCode;

  @Column(name = "email", unique = true, columnDefinition = "citext")
  private String email;

  @Column(name = "phone", unique = true, length = 20)
  private String phone;

  @Column(name = "phone_country_code", length = 5)
  private String phoneCountryCode;

  @Column(name = "full_name", nullable = false)
  private String fullName;

  @JsonIgnore
  @Column(name = "password_hash")
  private String passwordHash;

  @Column(name = "onboarding_pending", nullable = false)
  @Builder.Default
  private boolean onboardingPending = false;

  @JsonIgnore
  @Column(name = "google_subject", unique = true, length = 255)
  private String googleSubject;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 30)
  @Builder.Default
  private UserStatus status = UserStatus.ACTIVE;

  @Column(name = "email_verified_at")
  private Instant emailVerifiedAt;

  @Column(name = "phone_verified_at")
  private Instant phoneVerifiedAt;

  @JsonIgnore
  @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
  @Builder.Default
  private Set<UserRole> userRoles = new HashSet<>();

  public Set<String> getRoleNames() {
    return userRoles.stream()
        .map(userRole -> userRole.getRole().getName())
        .collect(Collectors.toSet());
  }
}
