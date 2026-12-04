package com.gii.api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class RequestReferenceFilter extends OncePerRequestFilter {
  public static final String ATTRIBUTE = "gii.requestId";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String id = UUID.randomUUID().toString();
    request.setAttribute(ATTRIBUTE, id);
    response.setHeader("X-Request-ID", id);
    String previous = MDC.get("requestId");
    MDC.put("requestId", id);
    try {
      chain.doFilter(request, response);
    } finally {
      if (response.getStatus() >= 400) {
        log.warn(
            "Request {} {} {} returned {}",
            id,
            request.getMethod(),
            request.getRequestURI(),
            response.getStatus());
      }
      if (previous == null) {
        MDC.remove("requestId");
      } else {
        MDC.put("requestId", previous);
      }
    }
  }
}
