package com.c360.pack;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything the engine needs to build Customer 360 for one tenant, as data instead of code.
 * The auto-mapper proposes it; an admin approves or edits it; the engine follows it.
 */
public record DomainPack(
        String tenantId,
        String domain,                 // banking, insurance, healthcare, real_estate, education, generic
        double confidence,             // 0..1, how sure the auto-mapper is about the domain
        Status status,
        CustomerSource customer,
        List<HoldingSource> holdings,
        List<TimelineSource> timeline,
        Set<String> maskedFields,      // "Module.Field" values masked on the server
        Map<String, Object> layout,    // labels + panels for the widget
        List<String> evidence) {       // why the auto-mapper decided what it did, shown to the admin

    public enum Status { PROPOSED, APPROVED }

    public record CustomerSource(String module, Map<String, String> fields) {}   // canonical -> source field

    public record HoldingSource(String module, String relatedList, String label,
                                String nameField, String valueField, String statusField,
                                String typeField, String refField) {}

    public record TimelineSource(String module, String relatedList, String channel,
                                 String timeField, String summaryField, String kindField) {}

    public DomainPack withStatus(Status s) {
        return new DomainPack(tenantId, domain, confidence, s, customer, holdings, timeline, maskedFields, layout, evidence);
    }
}
