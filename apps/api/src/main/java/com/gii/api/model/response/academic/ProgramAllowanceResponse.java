package com.gii.api.model.response.academic;

import java.math.BigDecimal;

public record ProgramAllowanceResponse(Integer limit, BigDecimal used, BigDecimal remaining) {}
