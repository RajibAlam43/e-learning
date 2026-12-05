package com.gii.api.service.payment;

import com.gii.api.model.request.payment.CreateCheckoutOrderItemRequest;
import com.gii.api.model.request.payment.CreateCheckoutOrderRequest;
import com.gii.api.model.response.payment.CheckoutOrderItemResponse;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.api.service.localization.LocalizedContentService;
import com.gii.api.service.storage.AssetUrlService;
import com.gii.common.entity.collection.Collection;
import com.gii.common.entity.collection.CollectionCourse;
import com.gii.common.entity.collection.CollectionEnrollment;
import com.gii.common.entity.course.Course;
import com.gii.common.entity.enrollment.Enrollment;
import com.gii.common.entity.order.Order;
import com.gii.common.entity.order.OrderItem;
import com.gii.common.entity.order.OrderItemCourse;
import com.gii.common.entity.user.User;
import com.gii.common.enums.EnrollmentStatus;
import com.gii.common.enums.OrderItemType;
import com.gii.common.enums.OrderProvider;
import com.gii.common.enums.OrderStatus;
import com.gii.common.enums.PublishStatus;
import com.gii.common.repository.collection.CollectionCourseRepository;
import com.gii.common.repository.collection.CollectionEnrollmentRepository;
import com.gii.common.repository.collection.CollectionRepository;
import com.gii.common.repository.course.CourseRepository;
import com.gii.common.repository.enrollment.EnrollmentRepository;
import com.gii.common.repository.order.OrderItemCourseRepository;
import com.gii.common.repository.order.OrderItemRepository;
import com.gii.common.repository.order.OrderRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class PendingCartOrderService {

  private static final long ORDER_EXPIRY_SECONDS = Duration.ofMinutes(30).getSeconds();

  private final CheckoutCourseSelectionService courseSelectionService;
  private final AutoCoveredCourseOrderService automaticCoverage;
  private final ProgramUpgradeDiscountService upgradeDiscounts;
  private final CourseCheckoutAccessService access;
  private final com.gii.common.service.payment.PaidOrderEnrollmentService paidOrders;
  private final com.gii.common.service.payment.EnrollmentMutationLockService mutationLock;
  private final CurrentUserService currentUserService;
  private final CourseRepository courseRepository;
  private final CollectionRepository collectionRepository;
  private final CollectionCourseRepository collectionCourseRepository;
  private final CollectionEnrollmentRepository collectionEnrollmentRepository;
  private final EnrollmentRepository enrollmentRepository;
  private final OrderRepository orderRepository;
  private final OrderItemRepository orderItemRepository;
  private final OrderItemCourseRepository orderItemCourseRepository;
  private final AssetUrlService assetUrlService;
  private final LocalizedContentService localizedContentService;
  private final OfferingEnrollmentPolicyService offeringEnrollmentPolicyService;
  private final PendingOrderEligibilityService pendingOrderEligibilityService;
  private final com.gii.api.service.academic.ProgramRegistrationAllowanceService programAllowance;
  private final com.gii.common.repository.academic.ProgramCourseRegistrationRepository
      programRegistrations;
  private final com.gii.api.service.collection.PurchasedCollectionCoursesService
      purchasedCurriculum;
  private final com.gii.common.service.payment.ProgramSnapshotService programSnapshots;
  private final com.gii.common.service.payment.CoursePrerequisiteEligibilityService prerequisites;

  public CheckoutOrderResponse execute(
      CreateCheckoutOrderRequest request, Authentication authentication) {
    User user = currentUserService.getCurrentUser(authentication);
    mutationLock.lock(user.getId());
    final Instant now = Instant.now();
    List<CreateCheckoutOrderItemRequest> requestedItems = request.items();
    validateNoDuplicateLines(requestedItems);
    var covered = automaticCoverage.attempt(request, authentication);
    if (covered != null) {
      return covered;
    }

    List<UUID> requestedCourseIds =
        requestedItems.stream()
            .filter(i -> i.itemType() == OrderItemType.COURSE)
            .map(CreateCheckoutOrderItemRequest::courseId)
            .toList();
    List<UUID> requestedCollectionIds =
        requestedItems.stream()
            .filter(i -> i.itemType() == OrderItemType.COLLECTION)
            .map(CreateCheckoutOrderItemRequest::collectionId)
            .toList();

    final Map<UUID, Course> coursesById = fetchPublishedCourses(requestedCourseIds);
    final Map<UUID, Collection> collectionsById = fetchPublishedCollections(requestedCollectionIds);
    if (collectionsById.values().stream()
        .anyMatch(p -> p.getPriceBdt() == null || p.getPriceBdt().signum() <= 0)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Full-program enrollment is not available for this program.");
    }

    for (UUID courseId : requestedCourseIds) {
      boolean currentlyOwned =
          enrollmentRepository
              .findByUserIdAndCourseIdAndStatus(user.getId(), courseId, EnrollmentStatus.ACTIVE)
              .filter(e -> e.getExpiresAt() == null || e.getExpiresAt().isAfter(now))
              .isPresent();
      if (currentlyOwned) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Already enrolled in this course");
      }
    }

    List<CollectionCourse> collectionCoursesForCart =
        requestedCollectionIds.isEmpty()
            ? List.of()
            : collectionCourseRepository.findByCollection_IdInWithCourse(requestedCollectionIds);
    final Map<UUID, List<CollectionCourse>> collectionCoursesByCollectionId =
        groupByCollection(collectionCoursesForCart);
    if (collectionCoursesForCart.stream()
        .anyMatch(row ->
            !row.getCollection().isCreditBased()
                && row.getCourse().getStatus() != PublishStatus.PUBLISHED)) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "A selected collection contains an unavailable course");
    }

    courseSelectionService.validate(
        java.util.stream.Stream.concat(
                coursesById.values().stream(),
                collectionCoursesForCart.stream()
                    .filter(row -> !row.getCollection().isCreditBased())
                    .map(CollectionCourse::getCourse))
            .toList());

    Set<UUID> collectionCourseIdsInCart = new HashSet<>();
    for (CollectionCourse cc : collectionCoursesForCart) {
      if (!cc.getCollection().isCreditBased()) {
        collectionCourseIdsInCart.add(cc.getCourse().getId());
      }
    }

    // Case 3: block course+collection overlap inside the same cart.
    for (UUID courseId : requestedCourseIds) {
      if (collectionCourseIdsInCart.contains(courseId)) {
        String courseTitle = coursesById.get(courseId).getTitle();
        throw new ResponseStatusException(
            HttpStatus.CONFLICT,
            "Course \""
                + courseTitle
                + "\" is already included in a selected collection. Remove individual course.");
      }
    }

    for (UUID requested : requestedCourseIds) {
      var course = coursesById.get(requested);
      if (prerequisites.hasCredit(user.getId(), course.getTemplate().getId())) {
        continue;
      }
      for (var row : collectionCoursesForCart) {
        var program = row.getCollection();
        if (program.isCreditBased()
            && row.getTemplate().getId().equals(course.getTemplate().getId())
            && (!Boolean.FALSE.equals(row.getIsMandatory())
                || course
                        .getCredits()
                        .compareTo(BigDecimal.valueOf(program.getElectiveCreditLimit()))
                    <= 0)) {
          throw new ResponseStatusException(
              HttpStatus.CONFLICT,
              "This course can be registered through the selected program; "
                  + "remove its separate purchase");
        }
      }
    }

    // Block standalone purchase only for access that can actually be used.
    Set<UUID> ownedCollectionIds =
        collectionEnrollmentRepository
            .findByUserIdAndStatus(user.getId(), EnrollmentStatus.ACTIVE)
            .stream()
            .filter(e -> e.getExpiresAt() == null || e.getExpiresAt().isAfter(now))
            .map(CollectionEnrollment::getCollection)
            .map(Collection::getId)
            .collect(java.util.stream.Collectors.toSet());
    for (UUID id : requestedCourseIds) {
      String error = access.error(user.getId(), coursesById.get(id));
      if (error != null) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, error);
      }
    }

    if (requestedCollectionIds.stream().anyMatch(ownedCollectionIds::contains)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Already enrolled in this program");
    }

    // Case 1: collection price is reduced by already-owned included courses.
    Set<UUID> ownedCourseIds =
        enrollmentRepository.findByUserIdAndStatus(user.getId(), EnrollmentStatus.ACTIVE).stream()
            .filter(e -> e.getExpiresAt() == null || e.getExpiresAt().isAfter(now))
            .map(Enrollment::getCourse)
            .map(Course::getId)
            .collect(java.util.stream.Collectors.toSet());

    Order reusablePendingOrder = findReusablePendingOrder(user.getId(), requestedItems);
    if (reusablePendingOrder != null) {
      BigDecimal currentTotal = BigDecimal.ZERO;
      boolean coursePricesMatch = true;
      var previousCoursePrices =
          orderItemRepository.findByOrderId(reusablePendingOrder.getId()).stream()
              .filter(item -> item.getItemType() == OrderItemType.COURSE)
              .collect(Collectors.toMap(item -> item.getCourse().getId(), OrderItem::getPriceBdt));
      for (var line : requestedItems) {
        if (line.itemType() == OrderItemType.COURSE) {
          var c = coursesById.get(line.courseId());
          var price = Boolean.TRUE.equals(c.getIsFree()) ? BigDecimal.ZERO : c.getPriceBdt();
          coursePricesMatch &= price.compareTo(previousCoursePrices.get(c.getId())) == 0;
          currentTotal = currentTotal.add(price);
        } else {
          var p = collectionsById.get(line.collectionId());
          if (!p.isCreditBased()) {
            currentTotal = reusablePendingOrder.getAmountBdt();
            break;
          }
          currentTotal =
              currentTotal.add(
                  p.getPriceBdt()
                      .subtract(
                          upgradeDiscounts.calculate(
                              p,
                              collectionCoursesByCollectionId.getOrDefault(p.getId(), List.of()),
                              user.getId())));
        }
      }
      if (coursePricesMatch && currentTotal.compareTo(reusablePendingOrder.getAmountBdt()) == 0) {
        pendingOrderEligibilityService.validate(reusablePendingOrder);
        return toCheckoutResponse(reusablePendingOrder, user);
      }
      reusablePendingOrder.setStatus(OrderStatus.CANCELLED);
      orderRepository.saveAndFlush(reusablePendingOrder);
    }

    Set<UUID> offeringsToReserve = new HashSet<>(requestedCourseIds);
    offeringsToReserve.addAll(collectionCourseIdsInCart);
    offeringsToReserve.removeAll(ownedCourseIds);
    Instant checkoutTime = now;
    offeringsToReserve.stream()
        .sorted()
        .map(courseId ->
            courseRepository
                .findByIdForUpdate(courseId)
                .orElseThrow(
                    () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found")))
        .forEach(course ->
            offeringEnrollmentPolicyService.validateCheckout(course, user.getId(), checkoutTime));

    Order order =
        orderRepository.save(
            Order.builder()
                .user(user)
                .amountBdt(BigDecimal.ZERO)
                .currency("BDT")
                .provider(OrderProvider.SSLCOMMERZ)
                .status(OrderStatus.PENDING)
                .build());

    BigDecimal subtotal = BigDecimal.ZERO;
    BigDecimal totalDiscount = BigDecimal.ZERO;
    List<OrderItem> orderItems = new ArrayList<>();
    List<CheckoutOrderItemResponse> responseItems = new ArrayList<>();
    Set<UUID> coursesCoveredByEarlierCollection = new HashSet<>();

    for (CreateCheckoutOrderItemRequest requestedItem : requestedItems) {
      if (requestedItem.itemType() == OrderItemType.COURSE) {
        Course course = coursesById.get(requestedItem.courseId());
        BigDecimal price =
            course.getIsFree() != null && course.getIsFree()
                ? BigDecimal.ZERO
                : course.getPriceBdt();
        BigDecimal discount = BigDecimal.ZERO;
        orderItems.add(
            OrderItem.builder()
                .order(order)
                .itemType(OrderItemType.COURSE)
                .course(course)
                .titleSnapshot(course.getTitle())
                .titleSnapshotEn(course.getTitleEn())
                .priceBdt(price)
                .discountBdt(discount)
                .build());
        responseItems.add(
            CheckoutOrderItemResponse.builder()
                .itemType(OrderItemType.COURSE)
                .courseId(course.getId())
                .collectionId(null)
                .courseName(localizedContentService.text(course.getTitle(), course.getTitleEn()))
                .courseSlug(course.getSlug())
                .courseThumbnailUrl(assetUrlService.publicUrl(course.getThumbnailObjectKey()))
                .originalPrice(price)
                .discountAmount(discount)
                .finalPrice(price.subtract(discount))
                .discountReason(null)
                .build());
        subtotal = subtotal.add(price);
        totalDiscount = totalDiscount.add(discount);
        continue;
      }

      Collection collection = collectionsById.get(requestedItem.collectionId());
      List<CollectionCourse> includedCourses =
          collectionCoursesByCollectionId.getOrDefault(collection.getId(), List.of());
      try {
        programSnapshots.validate(programSnapshots.capture(collection, includedCourses));
      } catch (com.gii.common.service.payment.EnrollmentPolicyViolationException exception) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage(), exception);
      }
      BigDecimal discount = BigDecimal.ZERO;
      boolean hasCollectionOverlapDiscount = false;
      for (CollectionCourse included :
          collection.isCreditBased() ? List.<CollectionCourse>of() : includedCourses) {
        UUID includedCourseId = included.getCourse().getId();
        if (ownedCourseIds.contains(includedCourseId)
            || coursesCoveredByEarlierCollection.contains(includedCourseId)) {
          BigDecimal includedPrice =
              Boolean.TRUE.equals(included.getCourse().getIsFree())
                  ? BigDecimal.ZERO
                  : included.getCourse().getPriceBdt();
          discount = discount.add(includedPrice);
          hasCollectionOverlapDiscount |=
              coursesCoveredByEarlierCollection.contains(includedCourseId);
        }
      }
      if (discount.compareTo(collection.getPriceBdt()) > 0) {
        discount = collection.getPriceBdt();
      }
      if (collection.isCreditBased()) {
        discount = upgradeDiscounts.calculate(collection, includedCourses, user.getId());
      }
      BigDecimal price = collection.getPriceBdt();

      orderItems.add(
          OrderItem.builder()
              .order(order)
              .itemType(OrderItemType.COLLECTION)
              .collection(collection)
              .programSnapshot(programSnapshots.capture(collection, includedCourses))
              .titleSnapshot(collection.getTitle())
              .titleSnapshotEn(collection.getTitleEn())
              .priceBdt(price)
              .discountBdt(discount)
              .build());
      responseItems.add(
          CheckoutOrderItemResponse.builder()
              .itemType(OrderItemType.COLLECTION)
              .courseId(null)
              .collectionId(collection.getId())
              .courseName(
                  localizedContentService.text(collection.getTitle(), collection.getTitleEn()))
              .courseSlug(collection.getSlug())
              .courseThumbnailUrl(assetUrlService.publicUrl(collection.getThumbnailObjectKey()))
              .originalPrice(price)
              .discountAmount(discount)
              .finalPrice(price.subtract(discount))
              .discountReason(
                  discount.signum() == 0
                      ? null
                      : hasCollectionOverlapDiscount
                          ? "OVERLAPPING_COLLECTION_COURSES"
                          : collection.isCreditBased()
                              ? "PREVIOUS_STANDALONE_CREDITS"
                              : "ALREADY_OWNED_INCLUDED_COURSES")
              .build());
      subtotal = subtotal.add(price);
      totalDiscount = totalDiscount.add(discount);
      (collection.isCreditBased() ? List.<CollectionCourse>of() : includedCourses)
          .stream()
              .map(included -> included.getCourse().getId())
              .forEach(coursesCoveredByEarlierCollection::add);
    }

    List<OrderItem> savedOrderItems = orderItemRepository.saveAll(orderItems);
    List<OrderItemCourse> collectionSnapshots = new ArrayList<>();
    for (OrderItem item : savedOrderItems) {
      if (item.getItemType() != OrderItemType.COLLECTION) {
        continue;
      }
      for (CollectionCourse included :
          collectionCoursesByCollectionId.getOrDefault(item.getCollection().getId(), List.of())) {
        collectionSnapshots.add(
            OrderItemCourse.builder()
                .orderItem(item)
                .course(included.getCourse())
                .position(included.getPosition())
                .isMandatory(included.getIsMandatory())
                .build());
      }
    }
    orderItemCourseRepository.saveAll(collectionSnapshots);
    orderRepository.flush();
    prerequisites.recordForOrder(
        order,
        java.util.stream.Stream.concat(
                requestedCourseIds.stream(), collectionCourseIdsInCart.stream())
            .distinct()
            .sorted()
            .map(id -> courseRepository.findById(id).orElseThrow())
            .toList());

    BigDecimal totalAmount = subtotal.subtract(totalDiscount);
    order.setAmountBdt(totalAmount);
    if (totalAmount.signum() == 0) {
      order.setStatus(OrderStatus.PAID);
      order.setPaidAt(Instant.now());
    }
    Order savedOrder = orderRepository.saveAndFlush(order);
    if (savedOrder.getStatus() == OrderStatus.PAID) {
      paidOrders.grant(savedOrder.getId());
    }

    Instant expiresAt = savedOrder.getCreatedAt().plusSeconds(ORDER_EXPIRY_SECONDS);
    return CheckoutOrderResponse.builder()
        .orderId(savedOrder.getId())
        .subtotal(subtotal)
        .totalDiscount(totalDiscount)
        .totalAmount(totalAmount)
        .currency(savedOrder.getCurrency())
        .items(responseItems)
        .status(savedOrder.getStatus())
        .expiresAt(expiresAt)
        .isExpired(Instant.now().isAfter(expiresAt))
        .customerEmail(user.getEmail())
        .customerPhone(user.getPhone())
        .nextAction("INITIATE_PAYMENT")
        .build();
  }

  private void validateNoDuplicateLines(List<CreateCheckoutOrderItemRequest> requestedItems) {
    Set<String> seen = new HashSet<>();
    for (CreateCheckoutOrderItemRequest item : requestedItems) {
      if (item.itemType() == OrderItemType.COURSE) {
        if (item.courseId() == null || item.collectionId() != null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Invalid COURSE checkout item payload");
        }
        if (!seen.add("COURSE:" + item.courseId())) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Duplicate course found in cart");
        }
      } else if (item.itemType() == OrderItemType.COLLECTION) {
        if (item.collectionId() == null || item.courseId() != null) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Invalid COLLECTION checkout item payload");
        }
        if (!seen.add("COLLECTION:" + item.collectionId())) {
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST, "Duplicate collection found in cart");
        }
      } else {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST, "Use semester enrollment checkout for a semester purchase");
      }
    }
  }

  private Map<UUID, Course> fetchPublishedCourses(List<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    List<Course> courses = courseRepository.findAllById(ids);
    Map<UUID, Course> map = new HashMap<>();
    for (Course course : courses) {
      if (course.getStatus() != PublishStatus.PUBLISHED) {
        continue;
      }
      map.put(course.getId(), course);
    }
    if (map.size() != new HashSet<>(ids).size()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more courses not found");
    }
    return map;
  }

  private Map<UUID, Collection> fetchPublishedCollections(List<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    List<Collection> collections =
        ids.stream()
            .distinct()
            .sorted()
            .map(id ->
                collectionRepository
                    .findByIdForUpdate(id)
                    .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found")))
            .filter(c -> c.getStatus() == PublishStatus.PUBLISHED)
            .toList();
    Map<UUID, Collection> map =
        collections.stream().collect(java.util.stream.Collectors.toMap(Collection::getId, c -> c));
    if (map.size() != new HashSet<>(ids).size()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "One or more collections not found");
    }
    return map;
  }

  private Map<UUID, List<CollectionCourse>> groupByCollection(List<CollectionCourse> rows) {
    Map<UUID, List<CollectionCourse>> out = new HashMap<>();
    for (CollectionCourse row : rows) {
      out.computeIfAbsent(row.getCollection().getId(), ignored -> new ArrayList<>()).add(row);
    }
    return out;
  }

  private Order findReusablePendingOrder(
      UUID userId, List<CreateCheckoutOrderItemRequest> requestedItems) {
    Instant now = Instant.now();
    Set<String> requestedKeys =
        requestedItems.stream().map(this::itemKey).collect(Collectors.toSet());
    int requestedSize = requestedItems.size();
    for (Order order : orderRepository.findByUserIdAndStatus(userId, OrderStatus.PENDING)) {
      if (!order.getCreatedAt().plusSeconds(ORDER_EXPIRY_SECONDS).isAfter(now)) {
        continue;
      }
      List<OrderItem> existingItems = orderItemRepository.findByOrderId(order.getId());
      if (existingItems.size() != requestedSize) {
        continue;
      }
      Set<String> existingKeys =
          existingItems.stream().map(this::itemKey).collect(Collectors.toSet());
      if (existingKeys.equals(requestedKeys)) {
        return order;
      }
    }
    return null;
  }

  private String itemKey(CreateCheckoutOrderItemRequest item) {
    return item.itemType() == OrderItemType.COURSE
        ? "COURSE:" + item.courseId()
        : "COLLECTION:" + item.collectionId();
  }

  private String itemKey(OrderItem item) {
    return item.getItemType() == OrderItemType.COURSE
        ? "COURSE:" + item.getCourse().getId()
        : "COLLECTION:" + item.getCollection().getId();
  }

  private CheckoutOrderResponse toCheckoutResponse(Order order, User user) {
    List<OrderItem> items = orderItemRepository.findByOrderId(order.getId());
    BigDecimal subtotal =
        items.stream().map(OrderItem::getPriceBdt).reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal totalDiscount =
        items.stream().map(OrderItem::getDiscountBdt).reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal totalAmount = subtotal.subtract(totalDiscount);
    List<CheckoutOrderItemResponse> responseItems =
        items.stream()
            .map(item ->
                CheckoutOrderItemResponse.builder()
                    .itemType(item.getItemType())
                    .courseId(item.getCourse() != null ? item.getCourse().getId() : null)
                    .collectionId(
                        item.getCollection() != null ? item.getCollection().getId() : null)
                    .courseName(
                        localizedContentService.text(
                            item.getTitleSnapshot(), item.getTitleSnapshotEn()))
                    .courseSlug(
                        item.getCourse() != null
                            ? item.getCourse().getSlug()
                            : item.getCollection().getSlug())
                    .courseThumbnailUrl(
                        assetUrlService.publicUrl(
                            item.getCourse() != null
                                ? item.getCourse().getThumbnailObjectKey()
                                : item.getCollection().getThumbnailObjectKey()))
                    .originalPrice(item.getPriceBdt())
                    .discountAmount(item.getDiscountBdt())
                    .finalPrice(item.getPriceBdt().subtract(item.getDiscountBdt()))
                    .discountReason(null)
                    .build())
            .toList();

    Instant expiresAt = order.getCreatedAt().plusSeconds(ORDER_EXPIRY_SECONDS);
    return CheckoutOrderResponse.builder()
        .orderId(order.getId())
        .subtotal(subtotal)
        .totalDiscount(totalDiscount)
        .totalAmount(totalAmount)
        .currency(order.getCurrency())
        .items(responseItems)
        .status(order.getStatus())
        .expiresAt(expiresAt)
        .isExpired(Instant.now().isAfter(expiresAt))
        .customerEmail(user.getEmail())
        .customerPhone(user.getPhone())
        .nextAction("INITIATE_PAYMENT")
        .build();
  }
}
