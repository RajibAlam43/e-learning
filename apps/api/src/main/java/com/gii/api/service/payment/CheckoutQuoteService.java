package com.gii.api.service.payment;

import com.gii.api.model.request.payment.CheckoutRequest;
import com.gii.api.model.response.payment.CheckoutQuoteResponse;
import com.gii.api.model.response.payment.CheckoutQuoteResponse.QuoteItem;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionEnrollmentRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.service.payment.SemesterEnrollmentPolicyService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CheckoutQuoteService {
  private final CurrentUserService users;
  private final CourseCheckoutAccessService access;
  private final CourseRepository courses;
  private final CollectionRepository programs;
  private final CollectionCourseRepository curriculum;
  private final CollectionEnrollmentRepository programEnrollments;
  private final EnrollmentRepository enrollments;
  private final SemesterRepository semesters;
  private final SemesterEnrollmentRepository passes;
  private final SemesterEnrollmentPolicyService semesterPolicy;
  private final OfferingEnrollmentPolicyService coursePolicy;
  private final CheckoutCourseSelectionService selection;
  private final ProgramUpgradeDiscountService upgrades;
  private final AssetUrlService assets;
  private final LocalizedContentService localized;
  private final AutoCoveredCourseOrderService coverage;

  public CheckoutQuoteResponse quote(CheckoutRequest request, Authentication auth) {
    UUID user =
        auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)
            ? users.getCurrentUserId(auth)
            : null;
    List<QuoteItem> lines = new ArrayList<>();
    List<String> errors = new ArrayList<>();
    var requested =
        request.items() == null
            ? List.<com.gii.api.model.request.payment.CreateCheckoutOrderItemRequest>of()
            : request.items();
    if (request.semesterId() != null) {
      if (!requested.isEmpty()) {
        throw bad("Purchase a semester separately from courses and programs.");
      }
      var semester =
          semesters.findById(request.semesterId()).orElseThrow(() -> bad("Semester not found."));
      String error = null;
      try {
        semesterPolicy.validatePurchase(semester, Instant.now());
      } catch (com.gii.common.service.payment.EnrollmentPolicyViolationException e) {
        error = e.getMessage();
      }
      if (user != null
          && passes
              .findByUserIdAndSemesterId(user, semester.getId())
              .filter(p -> p.isActive())
              .isPresent()) {
        error = "You already have this semester pass. Open Enrollment to enroll in courses.";
      }
      var price =
          semester.getEnrollmentPriceBdt() == null
              ? BigDecimal.ZERO
              : semester.getEnrollmentPriceBdt();
      lines.add(
          new QuoteItem(
              "SEMESTER",
              semester.getId(),
              semester.getName(),
              null,
              null,
              price,
              BigDecimal.ZERO,
              price,
              null,
              error,
              "/student/enrollment?semesterId=" + semester.getId(),
              semester.getCreditLimit()));
    } else {
      if (requested.isEmpty()) {
        throw bad("Select a course, semester or program.");
      }
      long collections =
          requested.stream().filter(i -> i.itemType() == OrderItemType.COLLECTION).count();
      if (collections > 0 && (collections != 1 || requested.size() != 1)) {
        throw bad("Purchase one program separately from courses and semesters.");
      }
      var seen = new java.util.HashSet<UUID>();
      var selected = new ArrayList<com.gii.common.entity.course.Course>();
      for (var item : requested) {
        if (item.itemType() == OrderItemType.COURSE
            && item.courseId() != null
            && item.collectionId() == null) {
          if (!seen.add(item.courseId())) {
            throw bad("Select each course once.");
          }
          var course =
              courses
                  .findById(item.courseId())
                  .filter(c -> c.getStatus() == PublishStatus.PUBLISHED)
                  .orElseThrow(() -> bad("Course is unavailable."));
          selected.add(course);
          String error = null;
          String access = null;
          if (user != null) {
            error = this.access.error(user, course);
            if (error != null) {
              access =
                  error.contains("Open My Programs") ? "/student/collections" : "/student/courses";
            } else {
              try {
                coursePolicy.validateCheckout(course, user, Instant.now());
              } catch (ResponseStatusException e) {
                error = e.getReason();
              }
            }
          }
          BigDecimal price =
              Boolean.TRUE.equals(course.getIsFree()) ? BigDecimal.ZERO : course.getPriceBdt();
          lines.add(
              new QuoteItem(
                  "COURSE",
                  course.getId(),
                  localized.text(course.getTitle(), course.getTitleEn()),
                  course.getSlug(),
                  assets.publicUrl(course.getThumbnailObjectKey()),
                  price,
                  BigDecimal.ZERO,
                  price,
                  null,
                  error,
                  access,
                  null));
        } else if (item.itemType() == OrderItemType.COLLECTION
            && item.collectionId() != null
            && item.courseId() == null) {
          var program =
              programs
                  .findById(item.collectionId())
                  .filter(p -> p.getStatus() == PublishStatus.PUBLISHED)
                  .orElseThrow(() -> bad("Program is unavailable."));
          if (program.getPriceBdt() == null || program.getPriceBdt().signum() <= 0) {
            throw bad("Full-program enrollment is not available for this program.");
          }
          String error =
              user != null
                      && programEnrollments
                          .findByUserIdAndCollectionId(user, program.getId())
                          .filter(e ->
                              e.getStatus() == EnrollmentStatus.ACTIVE
                                  && (e.getExpiresAt() == null
                                      || e.getExpiresAt().isAfter(Instant.now())))
                          .isPresent()
                  ? "You already have access to this program."
                  : null;
          var rows = curriculum.findByCollection_IdOrderByPositionAscWithCourse(program.getId());
          BigDecimal discount = upgrades.calculate(program, rows, user);
          if (!program.isCreditBased() && user != null) {
            discount =
                rows.stream()
                    .filter(r ->
                        enrollments
                            .findByUserIdAndCourseIdAndStatus(
                                user, r.getCourse().getId(), EnrollmentStatus.ACTIVE)
                            .filter(e ->
                                e.getExpiresAt() == null || e.getExpiresAt().isAfter(Instant.now()))
                            .isPresent())
                    .map(r ->
                        Boolean.TRUE.equals(r.getCourse().getIsFree())
                            ? BigDecimal.ZERO
                            : r.getCourse().getPriceBdt())
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .min(program.getPriceBdt());
          }
          lines.add(
              new QuoteItem(
                  "COLLECTION",
                  program.getId(),
                  localized.text(program.getTitle(), program.getTitleEn()),
                  program.getSlug(),
                  assets.publicUrl(program.getThumbnailObjectKey()),
                  program.getPriceBdt(),
                  discount,
                  program.getPriceBdt().subtract(discount),
                  discount.signum() > 0 ? "Previous standalone course purchases" : null,
                  error,
                  "/student/collections",
                  null));
        } else {
          throw bad("Invalid checkout item.");
        }
      }
      try {
        selection.validate(selected);
      } catch (ResponseStatusException e) {
        errors.add(e.getReason());
      }
      if (user != null && collections == 0) {
        var funding = coverage.plan(user, selected);
        lines =
            lines.stream()
                .map(line -> {
                  var source = funding.get(line.id());
                  var course =
                      selected.stream()
                          .filter(c -> c.getId().equals(line.id()))
                          .findFirst()
                          .orElseThrow();
                  var price =
                      com.gii.common.service.payment.CourseCoverageService.originalPrice(course);
                  var discount =
                      source != null && source.covered() && line.error() == null
                          ? com.gii.common.service.payment.CourseCoverageService.discount(
                              course, source)
                          : BigDecimal.ZERO;
                  return new QuoteItem(
                      line.itemType(),
                      line.id(),
                      line.title(),
                      line.slug(),
                      line.thumbnailUrl(),
                      price,
                      discount,
                      price.subtract(discount),
                      null,
                      line.error(),
                      line.accessUrl(),
                      line.creditLimit(),
                      source);
                })
                .toList();
      }
    }
    if (request.programId() != null
        && programs
            .findById(request.programId())
            .filter(p -> p.getStatus() == PublishStatus.PUBLISHED)
            .isEmpty()) {
      throw bad("The selected program is unavailable.");
    }
    BigDecimal subtotal =
        lines.stream().map(QuoteItem::originalPrice).reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal discount =
        lines.stream().map(QuoteItem::discountAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    return new CheckoutQuoteResponse(
        lines, subtotal, discount, subtotal.subtract(discount), "BDT", user != null, errors);
  }

  private ResponseStatusException bad(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }
}
