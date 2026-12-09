package com.c360.model;

import java.util.List;
import java.util.Map;

public record Customer360(
        String domain,
        CustomerProfile profile,
        List<Holding> holdings,
        List<TimelineEvent> timeline,
        Map<String, Object> insights) {}
