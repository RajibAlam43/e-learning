package com.gii.api.model.response.academic;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record EnrollmentSelectionResponse(
    List<UUID> courseTemplateIds,
    List<EnrollmentCatalogueResponse.Offering> offerings,
    BigDecimal selectedCredits,
    BigDecimal creditLimit,
    BigDecimal usedCredits,
    List<String> errors,
    boolean ownsSemester,
    List<UUID> availableCourseTemplateIds,
    java.util.Map<UUID, com.gii.common.service.payment.CourseCoverageService.Coverage>
        coverageByCourseTemplateId) {}
