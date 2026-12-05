package com.gii.api.service.auth;

import com.gii.api.exception.BadRequestApiException;
import com.gii.api.exception.UnauthorizedApiException;
import com.gii.api.model.request.auth.CompleteAccountRequest;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.util.IdentifierNormalizationUtil;
import com.gii.api.service.util.PasswordPolicyUtil;
import com.gii.common.entity.user.User;
import com.gii.common.entity.user.UserRole;
import com.gii.common.entity.user.UserRoleId;
import com.gii.common.enums.UserStatus;
import com.gii.common.enums.VerificationChannel;
import com.gii.common.enums.VerificationPurpose;
import com.gii.common.repository.user.RoleRepository;
import com.gii.common.repository.user.UserRepository;
import com.gii.common.repository.user.UserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class AuthEntryService {
  private final UserRepository users;
  private final RoleRepository roles;
  private final UserRoleRepository userRoles;
  private final GoogleAuthEmailLockService locks;
  private final VerificationCodeService codes;
  private final AuthEntryLimitService limits;
  private final CurrentUserService current;
  private final PasswordEncoder encoder;
  private final TransactionTemplate transactions;

  public record Entry(
      String nextStep,
      VerificationChannel channel,
      String identifier,
      VerificationPurpose purpose) {}

  public record Setup(String fullName, boolean needsPassword, boolean complete) {}

  public Entry start(String raw, String ip) {
    limits.check("entry-ip:" + ip, 300);
    var channel = raw.contains("@") ? VerificationChannel.EMAIL : VerificationChannel.PHONE;
    String identifier;
    try {
      identifier = IdentifierNormalizationUtil.normalizeIdentifier(channel, raw);
    } catch (IllegalArgumentException e) {
      throw new BadRequestApiException("Enter a valid email or Bangladesh mobile number.");
    }
    if (channel == VerificationChannel.EMAIL
        && !identifier.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
      throw new BadRequestApiException("Enter a valid email address.");
    }
    limits.check("entry-id:" + identifier, 10);
    return transactions.execute(status -> startAccount(channel, identifier));
  }

  private Entry startAccount(VerificationChannel channel, String identifier) {
    locks.lock(identifier);
    User user =
        (channel == VerificationChannel.EMAIL
                ? users.findByEmail(identifier)
                : users.findByPhone(identifier))
            .orElse(null);
    if (user == null) {
      user =
          users.saveAndFlush(
              User.builder()
                  .fullName("")
                  .onboardingPending(true)
                  .email(channel == VerificationChannel.EMAIL ? identifier : null)
                  .phone(channel == VerificationChannel.PHONE ? identifier : null)
                  .build());
      var role = roles.findByName("STUDENT").orElseThrow();
      var link =
          UserRole.builder()
              .user(user)
              .role(role)
              .id(UserRoleId.builder().userId(user.getId()).roleId(role.getId()).build())
              .build();
      userRoles.saveAndFlush(link);
    }
    if (user.getStatus() != UserStatus.ACTIVE) {
      throw new UnauthorizedApiException("Unable to sign in.");
    }
    var purpose =
        channel == VerificationChannel.EMAIL
            ? VerificationPurpose.EMAIL_VERIFICATION
            : VerificationPurpose.PHONE_VERIFICATION;
    boolean verified =
        channel == VerificationChannel.EMAIL
            ? user.getEmailVerifiedAt() != null
            : user.getPhoneVerifiedAt() != null;
    if (user.getPasswordHash() != null && verified) {
      return new Entry("PASSWORD", channel, identifier, purpose);
    }
    codes.generateAndSend(user.getId(), purpose, channel, identifier);
    return new Entry("VERIFY", channel, identifier, purpose);
  }

  @Transactional(readOnly = true)
  public Setup setup(Authentication auth) {
    var user = current.getCurrentUser(auth);
    return new Setup(
        user.getFullName(),
        user.getPasswordHash() == null && user.getGoogleSubject() == null,
        !user.getFullName().isBlank()
            && (user.getPasswordHash() != null || user.getGoogleSubject() != null));
  }

  @Transactional
  public Setup complete(CompleteAccountRequest request, Authentication auth) {
    var userId = current.getCurrentUserId(auth);
    locks.lock("account:" + userId);
    var user = users.findById(userId).orElseThrow();
    if (user.getEmailVerifiedAt() == null && user.getPhoneVerifiedAt() == null) {
      throw new BadRequestApiException("Verify your email or phone before finishing setup.");
    }
    if (user.getPasswordHash() == null && user.getGoogleSubject() == null) {
      PasswordPolicyUtil.validate(request.password());
      user.setPasswordHash(encoder.encode(request.password()));
    }
    user.setFullName(request.fullName().trim());
    user.setOnboardingPending(false);
    users.save(user);
    return new Setup(user.getFullName(), false, true);
  }
}
