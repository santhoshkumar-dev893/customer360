package com.c360.engine;

import com.c360.common.CustomerNotFoundException;
import com.c360.common.Masking;
import com.c360.config.C360Properties;
import com.c360.model.Customer360;
import com.c360.model.CustomerProfile;
import com.c360.model.Holding;
import com.c360.model.TimelineEvent;
import com.c360.pack.DomainPack;
import com.c360.pack.PackStore;
import com.c360.zoho.CrmClient;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/** Builds Customer 360 for any domain by following the tenant's approved DomainPack. No domain code here. */
@Service
public class Customer360Engine {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(Customer360Engine.class);
    private final PackStore packs;
    private final C360Properties props;
    private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

    public Customer360Engine(PackStore packs, C360Properties props) {
        this.packs = packs; this.props = props;
    }

    public DomainPack approvedPack(String tenant) {
        return packs.find(tenant).filter(p -> p.status() == DomainPack.Status.APPROVED)
                .orElseThrow(() -> new SetupRequiredException(tenant));
    }

    /** crm reads with the caller's own token, so Zoho's own permissions still apply to every record. */
    public Customer360 build(String tenant, String customerId, CrmClient crm) {
        var pack = approvedPack(tenant);
        int t = props.timeoutSeconds();
        var profile = CompletableFuture.supplyAsync(() -> profile(crm, pack, customerId), pool);
        var holdings = CompletableFuture.supplyAsync(() -> holdings(crm, pack, customerId), pool)
                .completeOnTimeout(List.of(), t, TimeUnit.SECONDS).exceptionally(ex -> List.of());
        var timeline = CompletableFuture.supplyAsync(() -> timeline(crm, pack, customerId, 20), pool)
                .completeOnTimeout(List.of(), t, TimeUnit.SECONDS).exceptionally(ex -> List.of());
        try {
            return new Customer360(pack.domain(), profile.join(), holdings.join(), timeline.join(), Map.of());
        } catch (java.util.concurrent.CompletionException e) {
            if (e.getCause() instanceof RuntimeException re) throw re;
            throw e;
        }
    }

    CustomerProfile profile(CrmClient crm, DomainPack pack, String id) {
        var c = pack.customer();
        var fields = String.join(",", c.fields().values());
        var r = crm.getRecord(c.module(), id, fields).orElseThrow(() -> new CustomerNotFoundException(id));
        java.util.function.Function<String, String> v = key -> {
            var field = c.fields().get(key);
            return field == null ? null : mask(pack, c.module(), field, display(r.get(field)));
        };
        return new CustomerProfile(id, v.apply("displayName"), v.apply("organisation"), v.apply("segment"),
                v.apply("email"), v.apply("phone"));
    }

    List<Holding> holdings(CrmClient crm, DomainPack pack, String id) {
        var out = new ArrayList<Holding>();
        for (var h : pack.holdings()) {
            var fields = Stream.of(h.nameField(), h.valueField(), h.statusField(), h.typeField(), h.refField())
                    .filter(Objects::nonNull).collect(Collectors.joining(","));
            for (var r : rows(crm, pack, id, h.module(), h.relatedList(), fields)) {
                var name = display(r.get(h.nameField()));
                var ref = h.refField() == null ? null : mask(pack, h.module(), h.refField(), display(r.get(h.refField())));
                out.add(new Holding(display(r.get("id")),
                        h.typeField() == null ? h.label() : display(r.get(h.typeField())),
                        ref == null ? name : name + " " + ref,
                        r.get(h.valueField()) instanceof Number n ? new BigDecimal(n.toString()) : null,
                        h.statusField() == null ? null : display(r.get(h.statusField())),
                        Map.of("source", h.label())));
            }
        }
        return out;
    }

    List<TimelineEvent> timeline(CrmClient crm, DomainPack pack, String id, int limit) {
        var out = new ArrayList<TimelineEvent>();
        for (var t : pack.timeline()) {
            var fields = Stream.of(t.timeField(), t.summaryField(), t.kindField())
                    .filter(Objects::nonNull).collect(Collectors.joining(","));
            for (var r : rows(crm, pack, id, t.module(), t.relatedList(), fields)) {
                out.add(new TimelineEvent(display(r.get(t.timeField())), t.channel(),
                        t.kindField() == null ? null : display(r.get(t.kindField())), display(r.get(t.summaryField()))));
            }
        }
        return out.stream()
                .sorted(Comparator.comparing(TimelineEvent::at, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(limit).toList();
    }

    /** A customer's records of one module: through its related list, or by querying the module's lookup to the customer. */
    private List<Map<String, Object>> rows(CrmClient crm, DomainPack pack, String id, String module, String relatedList, String fields) {
        try {
            return fetchRows(crm, pack, id, module, relatedList, fields);
        } catch (RuntimeException e) {
            // One unreachable source must not blank the whole panel.
            log.warn("Could not read {} for this customer: {}", module, e.getMessage());
            return List.of();
        }
    }

    private static List<Map<String, Object>> fetchRows(CrmClient crm, DomainPack pack, String id, String module, String relatedList, String fields) {
        if (relatedList != null && relatedList.startsWith("lookup:")) {
            return crm.byLookup(module, relatedList.substring("lookup:".length()), id, fields, 50);
        }
        return crm.related(pack.customer().module(), id, relatedList, fields);
    }

    private static String mask(DomainPack pack, String module, String field, String value) {
        if (value == null || !pack.maskedFields().contains(module + "." + field)) return value;
        return value.contains("@") ? Masking.email(value) : Masking.last4(value);
    }

    /** Lookups come back as {id, name}; show the name. */
    private static String display(Object o) {
        if (o instanceof Map<?, ?> m) return Objects.toString(m.get("name"), null);
        return o == null ? null : o.toString();
    }
}
