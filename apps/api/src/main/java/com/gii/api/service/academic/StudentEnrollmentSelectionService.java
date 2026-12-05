package com.gii.api.service.academic;

import com.gii.api.model.request.academic.EnrollmentSelectionRequest;
import com.gii.api.model.response.academic.EnrollmentCatalogueResponse;
import com.gii.api.model.response.academic.EnrollmentCatalogueResponse.CourseChoice;
import com.gii.api.model.response.academic.EnrollmentCatalogueResponse.Membership;
import com.gii.api.model.response.academic.EnrollmentCatalogueResponse.Offering;
import com.gii.api.model.response.academic.EnrollmentSelectionResponse;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.course.CourseTemplate;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.ProgramRegistrationStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.enums.StudyMode;
import com.gii.common.repository.academic.SemesterCourseRegistrationRepository;
import com.gii.common.repository.academic.SemesterEnrollmentRepository;
import com.gii.common.repository.academic.SemesterRepository;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.BlueprintCategoryRepository;
import com.gii.common.repository.course.CourseInstructorRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.course.CourseTemplateRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.service.payment.CourseEnrollmentPolicyService;
import com.gii.common.service.payment.CourseTimetableService;
import com.gii.common.service.payment.EnrollmentPolicyViolationException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudentEnrollmentSelectionService {
  private final CollectionRepository programs;
  private final CollectionCourseRepository memberships;
  private final CourseTemplateRepository templates;
  private final CourseRepository courses;
  private final BlueprintCategoryRepository categories;
  private final CourseInstructorRepository instructors;
  private final EnrollmentRepository enrollments;
  private final SemesterRepository semesters;
  private final SemesterEnrollmentRepository passes;
  private final SemesterCourseRegistrationRepository registrations;
  private final CourseEnrollmentPolicyService policy;
  private final com.gii.common.service.payment.CoursePrerequisiteEligibilityService prerequisites;
  private final CourseTimetableService timetable;
  private final LocalizedContentService localized;
  private final AssetUrlService assets;
  private final com.gii.api.service.enrollment.CurrentUserService users;
  private final com.gii.api.service.payment.SemesterCheckoutService semesterCheckout;
  private final com.gii.api.service.payment.PendingCartOrderService courseCheckout;
  private final com.gii.common.service.payment.SemesterSelectionEnrollmentService selections;
  private final com.gii.common.service.payment.EnrollmentMutationLockService mutationLock;
  private final com.gii.api.service.payment.AutoCoveredCourseOrderService coverage;

  public EnrollmentCatalogueResponse catalogue(UUID userId) {
    var published =
        programs.findAll().stream().filter(p -> p.getStatus() == PublishStatus.PUBLISHED).toList();
    var links =
        published.isEmpty()
            ? List.<com.gii.common.entity.collection.CollectionCourse>of()
            : memberships.findByCollection_IdInWithCourse(
                published.stream().map(p -> p.getId()).toList());
    var membershipsByTemplate =
        links.stream()
            .collect(
                Collectors.groupingBy(
                    c -> c.getTemplate().getId(),
                    Collectors.mapping(
                        c -> new Membership(c.getCollection().getId(), label(c.getTermLabel())),
                        Collectors.toList())));
    var planned = membershipsByTemplate.keySet();
    var publishedOfferingTemplates =
        courses.findAll().stream()
            .filter(c -> c.getStatus() == PublishStatus.PUBLISHED)
            .map(c -> c.getTemplate().getId())
            .collect(Collectors.toSet());
    var all =
        templates.findAll().stream()
            .filter(t ->
                t.getStatus() == PublishStatus.PUBLISHED
                    || planned.contains(t.getId())
                    || publishedOfferingTemplates.contains(t.getId()))
            .sorted(Comparator.comparing(CourseTemplate::getTitle))
            .toList();
    var ids = all.stream().map(CourseTemplate::getId).toList();
    var offered =
        ids.isEmpty()
            ? List.<Course>of()
            : courses.findByTemplateIdIn(ids).stream()
                .filter(c -> c.getStatus() == PublishStatus.PUBLISHED)
                .toList();
    var teacherNames =
        offered.isEmpty()
            ? Map.<UUID, List<String>>of()
            : instructors.findByCourseIds(offered.stream().map(Course::getId).toList()).stream()
                .collect(
                    Collectors.groupingBy(
                        i -> i.getCourse().getId(),
                        Collectors.mapping(
                            i -> i.getInstructor().getFullName(), Collectors.toList())));
    var categoryNames =
        categories.findAll().stream()
            .collect(
                Collectors.groupingBy(
                    c -> c.getTemplate().getId(),
                    Collectors.mapping(
                        c -> localized.text(c.getCategory().getName(), c.getCategory().getNameEn()),
                        Collectors.toList())));
    Instant now = Instant.now();
    Set<UUID> owned =
        enrollments.findByUserIdAndStatus(userId, EnrollmentStatus.ACTIVE).stream()
            .filter(e -> e.getExpiresAt() == null || now.isBefore(e.getExpiresAt()))
            .map(e -> e.getCourse().getId())
            .collect(Collectors.toSet());
    var byTemplate = offered.stream().collect(Collectors.groupingBy(c -> c.getTemplate().getId()));
    var rows =
        all.stream()
            .map(t ->
                new CourseChoice(
                    t.getId(),
                    localized.text(t.getTitle(), t.getTitleEn()),
                    assets.publicUrl(t.getThumbnailObjectKey()),
                    t.getCredits(),
                    t.getStudyMode(),
                    t.getLevel(),
                    t.getLanguage(),
                    categoryNames.getOrDefault(t.getId(), List.of()),
                    membershipsByTemplate.getOrDefault(t.getId(), List.of()),
                    byTemplate.getOrDefault(t.getId(), List.of()).stream()
                        .sorted(Comparator.comparing(Course::getSlug))
                        .map(c ->
                            offering(
                                c,
                                userId,
                                owned,
                                teacherNames.getOrDefault(c.getId(), List.of()),
                                Set.of()))
                        .toList(),
                    prerequisites.missing(userId, t.getId()).stream()
                        .map(required ->
                            new EnrollmentCatalogueResponse.MissingPrerequisite(
                                required.courseTemplateId(),
                                templates
                                    .findById(required.courseTemplateId())
                                    .map(template ->
                                        localized.text(template.getTitle(), template.getTitleEn()))
                                    .orElse(required.title())))
                        .toList()))
            .toList();
    var options =
        published.stream()
            .map(p ->
                new EnrollmentCatalogueResponse.Program(
                    p.getId(),
                    localized.text(p.getTitle(), p.getTitleEn()),
                    links.stream()
                        .filter(l -> l.getCollection().getId().equals(p.getId()))
                        .map(l -> label(l.getTermLabel()))
                        .distinct()
                        .toList()))
            .toList();
    return new EnrollmentCatalogueResponse(options, rows);
  }

  public EnrollmentSelectionResponse preview(UUID userId, EnrollmentSelectionRequest request) {
    var catalogue = catalogue(userId);
    var scope =
        catalogue.courses().stream()
            .filter(c ->
                request.programId() == null
                    || c.memberships().stream()
                        .anyMatch(m ->
                            m.programId().equals(request.programId())
                                && m.semester().equals(label(request.semesterLabel()))))
            .toList();
    if (request.programId() != null
        && catalogue.programs().stream()
            .noneMatch(p ->
                p.id().equals(request.programId())
                    && p.semesters().contains(label(request.semesterLabel())))) {
      throw bad("Choose a program and one of its curriculum semesters");
    }
    var pass =
        request.semesterId() == null
            ? null
            : passes
                .findByUserIdAndSemesterId(userId, request.semesterId())
                .filter(p -> p.isActive())
                .orElse(null);
    var previous =
        pass == null
            ? List.<com.gii.common.entity.academic.SemesterCourseRegistration>of()
            : registrations.findBySemesterEnrollmentIdAndStatus(
                pass.getId(), ProgramRegistrationStatus.ACTIVE);
    var scopeIds = scope.stream().map(CourseChoice::courseTemplateId).collect(Collectors.toSet());
    var ignored =
        previous.stream()
            .filter(r -> scopeIds.contains(r.getCourseTemplateId()))
            .map(r -> r.getCourseId())
            .collect(Collectors.toSet());
    final BigDecimal used =
        previous.stream()
            .filter(r -> !scopeIds.contains(r.getCourseTemplateId()))
            .map(r -> r.getCredits())
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    final BigDecimal limit =
        request.semesterId() == null
            ? null
            : pass != null
                ? pass.getCreditLimit()
                : semesters
                    .findById(request.semesterId())
                    .map(s -> s.getCreditLimit())
                    .orElseThrow(() -> bad("Semester not found"));
    var candidates = new LinkedHashMap<UUID, List<Course>>();
    var offeredById = new HashMap<UUID, Offering>();
    for (var row : scope) {
      var choices = new ArrayList<Course>();
      for (var summary : row.offerings()) {
        var course = courses.findById(summary.courseId()).orElseThrow();
        if (request.semesterId() != null
            && course.getStudyMode() != StudyMode.SELF_PACED
            && (course.getSemester() == null
                || !course.getSemester().getId().equals(request.semesterId()))) {
          continue;
        }
        boolean same = previous.stream().anyMatch(r -> r.getCourseId().equals(course.getId()));
        if (summary.enrolled() && !same) {
          continue;
        }
        try {
          if (!same) {
            policy.validateCandidate(course, userId, Instant.now(), ignored);
          } else if (!timetable.ready(course, Instant.now())) {
            continue;
          }
          choices.add(course);
          offeredById.put(course.getId(), summary);
        } catch (EnrollmentPolicyViolationException e) {
          /* Keep unavailable courses visible in the catalogue. */
        }
      }
      choices.sort(
          Comparator.comparing(
                  (Course c) -> previous.stream().noneMatch(r -> r.getCourseId().equals(c.getId())))
              .thenComparing(Course::getSlug));
      candidates.put(row.courseTemplateId(), choices);
    }
    List<UUID> selected =
        request.courseTemplateIds() == null
            ? scope.stream()
                .filter(c -> !candidates.get(c.courseTemplateId()).isEmpty())
                .filter(c ->
                    request.programId() != null
                        || previous.stream()
                            .anyMatch(r -> r.getCourseTemplateId().equals(c.courseTemplateId())))
                .map(CourseChoice::courseTemplateId)
                .toList()
            : request.courseTemplateIds();
    if (new HashSet<>(selected).size() != selected.size() || !scopeIds.containsAll(selected)) {
      throw bad("Select each course once from the chosen curriculum");
    }
    var problems = new ArrayList<String>();
    var groups =
        selected.stream()
            .map(id -> candidates.get(id))
            .sorted(Comparator.comparingInt(List::size))
            .toList();
    var chosen = new ArrayList<Course>();
    if (groups.stream().anyMatch(List::isEmpty)) {
      problems.add("UNAVAILABLE");
    } else if (!choose(groups, 0, chosen, new HashMap<>(), new int[] {0})) {
      chosen.clear();
      problems.add("CONFLICT");
    }
    BigDecimal credits =
        scope.stream()
            .filter(c -> selected.contains(c.courseTemplateId()))
            .map(c ->
                previous.stream()
                    .filter(r -> r.getCourseTemplateId().equals(c.courseTemplateId()))
                    .findFirst()
                    .map(r -> r.getCredits())
                    .orElse(c.credits()))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    if (limit != null && credits.add(used).compareTo(limit) > 0) {
      problems.add("CREDIT_LIMIT");
    }
    if (selected.isEmpty() && pass == null) {
      problems.add("EMPTY_SELECTION");
    }
    chosen.sort(Comparator.comparingInt(c -> selected.indexOf(c.getTemplate().getId())));
    var funding = coverage.plan(userId, chosen);
    var coverageByTemplate =
        new LinkedHashMap<UUID, com.gii.common.service.payment.CourseCoverageService.Coverage>();
    chosen.forEach(c -> coverageByTemplate.put(c.getTemplate().getId(), funding.get(c.getId())));
    for (var entry : candidates.entrySet()) {
      if (!coverageByTemplate.containsKey(entry.getKey()) && !entry.getValue().isEmpty()) {
        var candidate = entry.getValue().getFirst();
        var proposed = new ArrayList<>(chosen);
        proposed.add(candidate);
        coverageByTemplate.put(
            entry.getKey(), coverage.plan(userId, proposed).get(candidate.getId()));
      }
    }
    return new EnrollmentSelectionResponse(
        selected,
        chosen.stream()
            .map(c -> {
              var original = offeredById.get(c.getId());
              return new Offering(
                  original.courseId(),
                  original.courseTemplateId(),
                  original.title(),
                  original.slug(),
                  original.priceBdt(),
                  original.semesterId(),
                  original.semesterName(),
                  original.timezone(),
                  original.startsAt(),
                  original.endsAt(),
                  original.weeklyTimetable(),
                  original.classTimes(),
                  original.instructorNames(),
                  original.available(),
                  original.unavailableReason(),
                  original.enrolled(),
                  funding.get(c.getId()));
            })
            .toList(),
        credits,
        limit,
        used,
        problems,
        pass != null,
        candidates.entrySet().stream()
            .filter(e -> !e.getValue().isEmpty())
            .map(Map.Entry::getKey)
            .toList(),
        coverageByTemplate);
  }

  @Transactional
  public com.gii.api.model.response.payment.CheckoutOrderResponse confirm(
      EnrollmentSelectionRequest request, org.springframework.security.core.Authentication auth) {
    try {
      return confirmSelection(request, auth);
    } catch (EnrollmentPolicyViolationException e) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage(), e);
    }
  }

  private com.gii.api.model.response.payment.CheckoutOrderResponse confirmSelection(
      EnrollmentSelectionRequest request, org.springframework.security.core.Authentication auth) {
    UUID userId = users.getCurrentUserId(auth);
    mutationLock.lock(userId);
    if (request.courseTemplateIds() == null) {
      throw bad("Review the selected courses before enrolling");
    }
    var result = preview(userId, request);
    if (!result.errors().isEmpty()) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Review your course selection: " + String.join(", ", result.errors()));
    }
    var ids = result.offerings().stream().map(Offering::courseId).toList();
    if (request.expectedCourseIds() == null
        || !new HashSet<>(ids).equals(new HashSet<>(request.expectedCourseIds()))) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Available batches have changed. Review the updated class times before continuing");
    }
    if (request.semesterId() != null) {
      var owned =
          passes.findForUpdate(userId, request.semesterId()).filter(p -> p.isActive()).orElse(null);
      if (owned != null) {
        var scope =
            request.programId() == null
                ? catalogue(userId).courses().stream()
                    .map(CourseChoice::courseTemplateId)
                    .collect(Collectors.toSet())
                : catalogue(userId).courses().stream()
                    .filter(c ->
                        c.memberships().stream()
                            .anyMatch(m ->
                                m.programId().equals(request.programId())
                                    && m.semester().equals(label(request.semesterLabel()))))
                    .map(CourseChoice::courseTemplateId)
                    .collect(Collectors.toSet());
        selections.apply(owned, scope, ids, false);
        return com.gii.api.model.response.payment.CheckoutOrderResponse.builder()
            .status(com.gii.common.enums.OrderStatus.PAID)
            .nextAction("ENROLLED")
            .build();
      }
      return semesterCheckout.create(request.semesterId(), auth, ids);
    }
    return courseCheckout.execute(
        new com.gii.api.model.request.payment.CreateCheckoutOrderRequest(
            ids.stream()
                .map(id ->
                    new com.gii.api.model.request.payment.CreateCheckoutOrderItemRequest(
                        com.gii.common.enums.OrderItemType.COURSE, id, null))
                .toList()),
        auth);
  }

  private boolean choose(
      List<List<Course>> groups,
      int index,
      List<Course> chosen,
      Map<String, Boolean> conflicts,
      int[] visits) {
    if (index == groups.size()) {
      return true;
    }
    if (++visits[0] > 25000) {
      return false;
    }
    for (var course : groups.get(index)) {
      boolean clash =
          chosen.stream()
              .anyMatch(other ->
                  conflicts.computeIfAbsent(
                      course.getId().compareTo(other.getId()) < 0
                          ? course.getId() + ":" + other.getId()
                          : other.getId() + ":" + course.getId(),
                      ignored -> timetable.overlaps(course, other, Instant.now())));
      if (clash) {
        continue;
      }
      chosen.add(course);
      if (choose(groups, index + 1, chosen, conflicts, visits)) {
        return true;
      }
      chosen.removeLast();
    }
    return false;
  }

  private Offering offering(
      Course c, UUID userId, Set<UUID> owned, List<String> names, Set<UUID> ignored) {
    String reason = null;
    if (owned.contains(c.getId())) {
      reason = "ALREADY_ENROLLED";
    } else {
      try {
        policy.validateCandidate(c, userId, Instant.now(), ignored);
      } catch (EnrollmentPolicyViolationException e) {
        String text = e.getMessage();
        reason =
            text.contains("timetable")
                ? "TIMETABLE_PENDING"
                : text.contains("capacity")
                    ? "FULL"
                    : text.contains("conflict")
                        ? "CONFLICT"
                        : text.contains("prerequisite") || text.contains("required course")
                            ? "PREREQUISITE"
                            : "NOT_OPEN";
      }
    }
    return new Offering(
        c.getId(),
        c.getTemplate().getId(),
        localized.text(c.getTitle(), c.getTitleEn()),
        c.getSlug(),
        c.getPriceBdt(),
        c.getSemester() == null ? null : c.getSemester().getId(),
        c.getSemester() == null ? null : c.getSemester().getName(),
        c.getTimezone(),
        c.getStartsAt(),
        c.getEndsAt(),
        c.getWeeklyTimetable(),
        timetable
            .periods(
                c,
                Instant.now(),
                c.getEndsAt() == null ? Instant.now().plusSeconds(86400L * 90) : c.getEndsAt())
            .stream()
            .limit(12)
            .toList(),
        names,
        reason == null,
        reason,
        owned.contains(c.getId()),
        coverage.plan(userId, List.of(c)).get(c.getId()));
  }

  private String label(String value) {
    return value == null ? "" : value.trim();
  }

  private ResponseStatusException bad(String message) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }
}
