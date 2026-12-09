package com.c360.setup;

import com.c360.pack.DomainPack.HoldingSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Default wording and panels per domain. The admin can edit the result before approving. */
final class Layouts {
    private Layouts() {}

    private static final Map<String, List<String>> WORDS = Map.of(
            "banking", List.of("Customer", "Accounts & Loans", "Balance", "Recent interactions"),
            "insurance", List.of("Policyholder", "Policies", "Sum assured", "Claims & interactions"),
            "healthcare", List.of("Patient", "Plans & Services", "Amount", "Visits & interactions"),
            "real_estate", List.of("Buyer", "Properties", "Value", "Site visits & interactions"),
            "education", List.of("Student", "Enrolments", "Fee", "Interactions"),
            "generic", List.of("Customer", "Holdings", "Value", "Interactions"));

    static Map<String, Object> forDomain(String domain, List<HoldingSource> holdings) {
        var w = WORDS.getOrDefault(domain, WORDS.get("generic"));
        var holdingsLabel = "generic".equals(domain) && holdings.size() == 1 ? holdings.getFirst().label() : w.get(1);
        var panels = new ArrayList<Map<String, Object>>();
        panels.add(Map.of("type", "profile-card", "fields", List.of("displayName", "organisation", "segment", "email", "phone")));
        if (!holdings.isEmpty()) {
            panels.add(Map.of("type", "holdings-table", "columns", List.of(
                    Map.of("key", "label", "title", "Name"),
                    Map.of("key", "value", "title", w.get(2), "format", "inr"),
                    Map.of("key", "status", "title", "Status"))));
        }
        panels.add(Map.of("type", "timeline", "limit", 20));
        return Map.of("domain", domain,
                "labels", Map.of("customer", w.get(0), "holdings", holdingsLabel, "timeline", w.get(3)),
                "panels", panels);
    }
}
