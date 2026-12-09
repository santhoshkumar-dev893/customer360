package com.c360.setup;

import com.c360.pack.DomainPack;
import com.c360.pack.DomainPack.CustomerSource;
import com.c360.pack.DomainPack.HoldingSource;
import com.c360.pack.DomainPack.TimelineSource;
import com.c360.setup.OrgSchema.FieldMeta;
import com.c360.setup.OrgSchema.ModuleMeta;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;

/**
 * Turns an org's schema into a proposed DomainPack: which module is the customer, which modules are
 * their holdings, which are interactions, what to mask and how to label it all.
 */
@Component
public class AutoMapper {
    private static final Set<String> ACTIVITY = Set.of("Calls", "Events", "Tasks", "Cases");
    private static final Set<String> NOT_HOLDINGS = Set.of("Contacts", "Accounts", "Leads", "Campaigns",
            "Solutions", "Vendors", "Price_Books", "Products", "Purchase_Orders");
    private static final Set<String> SENSITIVE = Set.of("account number", "account no", "policy number", "policy no",
            "card number", "pan", "aadhaar", "aadhar", "passport", "ssn", "date of birth", "dob", "mobile", "phone");

    private final DomainDetector detector = new DomainDetector();

    public DomainPack propose(String tenantId, OrgSchema schema) {
        var evidence = new ArrayList<String>();
        var domain = detector.detect(schema);
        evidence.addAll(domain.evidence());

        var customer = pickCustomer(schema);
        evidence.add("Customer record: " + customer.label() + " (" + customer.apiName() + ").");

        var holdings = new ArrayList<HoldingSource>();
        schema.modules().stream()
                .filter(m -> !ACTIVITY.contains(m.apiName()) && !NOT_HOLDINGS.contains(m.apiName()))
                .filter(m -> linksTo(m, customer) && money(m).isPresent())
                .sorted(Comparator.comparing(ModuleMeta::apiName))
                .forEach(m -> {
                    var name = nameField(m);
                    var h = new HoldingSource(m.apiName(), relatedList(customer, m), m.label(),
                            name, money(m).map(FieldMeta::apiName).orElse(null),
                            pick(m, f -> isPicklist(f) && f.words().matches(".*\\b(status|stage)\\b.*")),
                            pick(m, f -> isPicklist(f) && f.words().matches(".*\\b(type|product|plan|category)\\b.*")),
                            pick(m, f -> isText(f) && !f.apiName().equals(name)
                                    && f.words().matches(".*\\b(number|no|num|ref|reference)\\b.*")));
                    holdings.add(h);
                    evidence.add("Holding: " + m.label() + ", because it links to " + customer.label()
                            + " and has an amount field (" + h.valueField() + ").");
                });

        var timeline = new ArrayList<TimelineSource>();
        addTimeline(timeline, schema, customer, "Calls", "CALL", "Call_Start_Time", "Subject", "Call_Type");
        addTimeline(timeline, schema, customer, "Events", "MEETING", "Start_DateTime", "Event_Title", null);
        addTimeline(timeline, schema, customer, "Cases", "CASE", "Created_Time", "Subject", "Status");
        addTimeline(timeline, schema, customer, "Tasks", "TASK", "Due_Date", "Subject", "Status");
        timeline.forEach(t -> evidence.add("Timeline: " + t.module() + " as " + t.channel() + "."));

        var masked = new LinkedHashSet<String>();
        for (var m : schema.modules()) {
            if (!m.apiName().equals(customer.apiName()) && holdings.stream().noneMatch(h -> h.module().equals(m.apiName()))) continue;
            for (var f : m.fields()) {
                if (f.masked() || "email".equals(f.dataType()) || "phone".equals(f.dataType())
                        || SENSITIVE.stream().anyMatch(s -> f.words().matches(".*\\b" + s + "\\b.*"))) {
                    masked.add(m.apiName() + "." + f.apiName());
                }
            }
        }
        holdings.stream().filter(h -> h.refField() != null).forEach(h -> masked.add(h.module() + "." + h.refField()));
        if (!masked.isEmpty()) evidence.add("Masked on the server: " + String.join(", ", masked) + ".");

        return new DomainPack(tenantId, domain.domain(), domain.confidence(), DomainPack.Status.PROPOSED,
                new CustomerSource(customer.apiName(), customerFields(customer)),
                holdings, timeline, masked, Layouts.forDomain(domain.domain(), holdings), evidence);
    }

    private static ModuleMeta pickCustomer(OrgSchema schema) {
        var contacts = schema.module("Contacts");
        if (contacts != null) return contacts;
        return schema.modules().stream()
                .filter(m -> m.fields().stream().anyMatch(f -> "email".equals(f.dataType())))
                .filter(m -> m.fields().stream().anyMatch(f -> "phone".equals(f.dataType())))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No module looks like a customer (needs email and phone fields)."));
    }

    private static Map<String, String> customerFields(ModuleMeta c) {
        var map = new LinkedHashMap<String, String>();
        put(map, "displayName", c, f -> f.apiName().equals("Full_Name") || f.apiName().equals("Name"));
        put(map, "organisation", c, f -> "lookup".equals(f.dataType()) && "Accounts".equals(f.lookupModule()));
        put(map, "email", c, f -> "email".equals(f.dataType()));
        put(map, "phone", c, f -> "phone".equals(f.dataType()));
        put(map, "segment", c, f -> isPicklist(f) && f.words().matches(".*\\b(segment|tier|category|source)\\b.*"));
        return map;
    }

    private static void put(Map<String, String> map, String key, ModuleMeta m, Predicate<FieldMeta> p) {
        m.fields().stream().filter(p).findFirst().ifPresent(f -> map.put(key, f.apiName()));
    }

    private static void addTimeline(List<TimelineSource> out, OrgSchema s, ModuleMeta customer, String module,
                                    String channel, String time, String summary, String kind) {
        var m = s.module(module);
        if (m == null || !m.has(time) || !m.has(summary)) return;
        out.add(new TimelineSource(module, relatedList(customer, m), channel, time, summary,
                kind != null && m.has(kind) ? kind : null));
    }

    private static boolean linksTo(ModuleMeta m, ModuleMeta customer) {
        return customer.relatedLists().containsKey(m.apiName())
                || m.fields().stream().anyMatch(f -> customer.apiName().equals(f.lookupModule()));
    }

    private static String relatedList(ModuleMeta customer, ModuleMeta m) {
        return customer.relatedLists().getOrDefault(m.apiName(), m.apiName());
    }

    private static Optional<FieldMeta> money(ModuleMeta m) {
        // Charges and deductions (tax, discount, duty) are never the headline value of a holding.
        var money = m.fields().stream().filter(f -> "currency".equals(f.dataType()))
                .filter(f -> !f.words().matches(".*\\b(discount|tax|duty|excise|vat|gst|adjustment|fee)\\b.*")).toList();
        // What the customer holds right now (outstanding, balance) beats what was agreed (sanctioned, limit).
        return money.stream().filter(f -> f.words().matches(".*\\b(outstanding|balance)\\b.*")).findFirst()
                .or(() -> money.stream().filter(f -> f.words().matches(".*\\bgrand total\\b.*")).findFirst())
                .or(() -> money.stream()
                        .filter(f -> f.words().matches(".*\\b(amount|balance|premium|sum|value|outstanding|price|total)\\b.*"))
                        .findFirst())
                .or(() -> money.stream().findFirst());
    }

    private static String nameField(ModuleMeta m) {
        // Address parts such as Billing_..._Name are text fields ending in _Name, but never the record's name.
        Predicate<FieldMeta> notAddress = f -> !f.words().matches(".*\\b(billing|shipping|mailing|address|street|flat|house|building|city|state|zip|code|country)\\b.*");
        var subject = pick(m, f -> isText(f) && f.apiName().equals("Subject"));
        if (subject != null) return subject;
        var named = pick(m, f -> isText(f) && notAddress.test(f) && f.apiName().endsWith("_Name") && !f.apiName().equals("Account_Name"));
        return named != null ? named : pick(m, f -> isText(f) && f.apiName().equals("Name"));
    }

    private static String pick(ModuleMeta m, Predicate<FieldMeta> p) {
        return m.fields().stream().filter(p).map(FieldMeta::apiName).findFirst().orElse(null);
    }

    private static boolean isPicklist(FieldMeta f) { return "picklist".equals(f.dataType()); }
    private static boolean isText(FieldMeta f) { return "text".equals(f.dataType()); }
}
