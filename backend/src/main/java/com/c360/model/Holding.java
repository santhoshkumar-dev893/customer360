package com.c360.model;

import java.math.BigDecimal;
import java.util.Map;

public record Holding(
        String id,
        String type,        // SAVINGS_ACCOUNT, HOME_LOAN, TERM_POLICY, HEALTH_PLAN ...
        String label,       // already masked, ready to display
        BigDecimal value,
        String status,
        Map<String, Object> attributes) {}
