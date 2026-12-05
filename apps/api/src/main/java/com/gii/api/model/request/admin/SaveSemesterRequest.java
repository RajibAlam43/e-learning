package com.gii.api.model.request.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

public record SaveSemesterRequest(
    @NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9_-]+") String code,
    @NotBlank @Size(max = 150) String name,
    @NotNull Instant startsAt,
    @NotNull Instant endsAt,
    @NotNull Instant registrationStartsAt,
    @NotNull Instant registrationEndsAt,
    Boolean enrollmentEnabled,
    @jakarta.validation.constraints.DecimalMin("0.01")
        @jakarta.validation.constraints.Digits(integer = 10, fraction = 2)
        java.math.BigDecimal enrollmentPriceBdt,
    @jakarta.validation.constraints.DecimalMin("0.1")
        @jakarta.validation.constraints.DecimalMax("18")
        @jakarta.validation.constraints.Digits(integer = 2, fraction = 1)
        java.math.BigDecimal creditLimit) {
  public SaveSemesterRequest {
    // Match PostgreSQL precision before validating or comparing enrollment windows.
    startsAt = microseconds(startsAt);
    endsAt = microseconds(endsAt);
    registrationStartsAt = microseconds(registrationStartsAt);
    registrationEndsAt = microseconds(registrationEndsAt);
  }

  private static Instant microseconds(Instant value) {
    return value == null ? null : value.truncatedTo(ChronoUnit.MICROS);
  }
}
