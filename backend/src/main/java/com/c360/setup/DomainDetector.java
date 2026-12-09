package com.c360.setup;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Guesses the org's business domain from the words in its module names, field names and picklist values.
 * Rule-based on purpose: it is explainable to the admin and needs no data to leave the org.
 * An AI step can refine it later for orgs where the rules are unsure.
 */
public class DomainDetector {
    static final Map<String, List<String>> VOCAB = new LinkedHashMap<>();
    static {
        VOCAB.put("banking", List.of("ifsc", "account number", "loan", "emi", "branch", "kyc", "deposit",
                "savings", "current account", "overdraft", "credit card", "debit card", "interest rate", "tenure", "mortgage"));
        VOCAB.put("insurance", List.of("policy", "premium", "claim", "sum assured", "insured", "nominee",
                "underwriting", "rider", "renewal", "coverage", "beneficiary", "endorsement"));
        VOCAB.put("healthcare", List.of("patient", "appointment", "diagnosis", "doctor", "physician",
                "prescription", "admission", "treatment", "lab test", "insurance provider"));
        VOCAB.put("real_estate", List.of("property", "plot", "sqft", "square feet", "site visit", "booking amount",
                "floor", "tower", "unit no", "possession", "carpet area", "builder"));
        VOCAB.put("education", List.of("student", "course", "enrolment", "enrollment", "admission", "semester",
                "fee", "batch", "counsellor", "counselor", "degree", "campus"));
    }

    public record Result(String domain, double confidence, List<String> evidence) {}

    public Result detect(OrgSchema schema) {
        var text = new StringBuilder();
        schema.modules().forEach(m -> {
            text.append(' ').append(m.label().toLowerCase());
            m.fields().forEach(f -> {
                text.append(' ').append(f.words());
                f.picklistValues().forEach(v -> text.append(' ').append(v.toLowerCase()));
            });
        });
        var all = text.toString().replace('_', ' ');

        String best = "generic";
        int bestHits = 0, total = 0;
        List<String> bestWords = List.of();
        for (var e : VOCAB.entrySet()) {
            var words = e.getValue().stream()
                    .filter(w -> Pattern.compile("\\b" + Pattern.quote(w) + "s?\\b").matcher(all).find())
                    .toList();
            total += words.size();
            if (words.size() > bestHits) { best = e.getKey(); bestHits = words.size(); bestWords = words; }
        }
        if (bestHits < 2) {
            return new Result("generic", 0.0, List.of("No domain-specific vocabulary found, so the generic layout is used."));
        }
        double confidence = Math.round(100.0 * bestHits / total) / 100.0;
        return new Result(best, confidence,
                List.of("Domain '" + best + "' because the CRM uses: " + String.join(", ", bestWords) + "."));
    }
}
