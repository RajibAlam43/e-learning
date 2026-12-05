package com.gii.api.service.payment;

import com.gii.api.model.request.payment.CheckoutRequest;
import com.gii.api.model.request.payment.CreateCheckoutOrderRequest;
import com.gii.api.model.response.payment.CheckoutOrderResponse;
import com.gii.api.service.enrollment.CurrentUserService;
import com.gii.common.repository.order.OrderRepository;
import com.gii.common.service.payment.EnrollmentMutationLockService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional
public class UnifiedCheckoutService {
  private final CurrentUserService users;
  private final EnrollmentMutationLockService locks;
  private final CheckoutQuoteService quotes;
  private final PendingCartOrderService carts;
  private final SemesterCheckoutService semesters;
  private final OrderRepository orders;

  public CheckoutOrderResponse create(CheckoutRequest request, Authentication auth) {
    var user = users.getCurrentUser(auth);
    locks.lock(user.getId());
    if (!Boolean.TRUE.equals(request.agreedToTerms())) {
      throw bad("Accept the terms before continuing.");
    }
    if (user.isOnboardingPending()
        || user.getFullName().isBlank()
        || (user.getEmailVerifiedAt() == null && user.getPhoneVerifiedAt() == null)) {
      throw bad("Finish your verified account profile before paying.");
    }
    var quote = quotes.quote(request, auth);
    var errors = new java.util.ArrayList<>(quote.errors());
    quote.items().stream()
        .filter(i -> i.error() != null)
        .forEach(i -> errors.add(i.title() + ": " + i.error()));
    if (!errors.isEmpty()) {
      throw bad(String.join(" ", errors));
    }
    if (request.expectedTotal() == null
        || request.expectedTotal().compareTo(quote.totalAmount()) != 0) {
      throw bad("Your total has changed. Review the updated price before paying.");
    }
    var response =
        request.semesterId() != null
            ? semesters.create(request.semesterId(), auth)
            : carts.execute(new CreateCheckoutOrderRequest(request.items()), auth);
    if (response.totalAmount().compareTo(quote.totalAmount()) != 0) {
      throw bad("Your total has changed. Review the updated price before paying.");
    }
    if (request.programId() != null) {
      var order = orders.findById(response.orderId()).orElseThrow();
      order.setPreferredProgramId(request.programId());
      orders.save(order);
    }
    return response;
  }

  private ResponseStatusException bad(String message) {
    return new ResponseStatusException(HttpStatus.CONFLICT, message);
  }
}
