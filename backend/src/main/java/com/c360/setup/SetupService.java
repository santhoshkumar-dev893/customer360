package com.c360.setup;

import com.c360.config.C360Properties;
import com.c360.engine.SetupRequiredException;
import com.c360.pack.DomainPack;
import com.c360.pack.PackStore;
import com.c360.security.ApiAccessException;
import com.c360.zoho.CrmClient;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class SetupService {
    private final SchemaScanner scanner;
    private final AutoMapper mapper;
    private final PackStore packs;
    private final int cooldownSeconds;
    private final Map<String, Instant> lastScan = new ConcurrentHashMap<>();

    public SetupService(SchemaScanner scanner, AutoMapper mapper, PackStore packs, C360Properties props) {
        this.scanner = scanner; this.mapper = mapper; this.packs = packs;
        this.cooldownSeconds = props.scanCooldownSeconds();
    }

    /**
     * Scan the org with the admin's own token and store a proposal. One scan per org per cooldown, because
     * each scan makes many Zoho metadata calls. An approved pack stays live until the new proposal is approved.
     */
    public DomainPack scan(String tenant, CrmClient crm) {
        var now = Instant.now();
        var prev = lastScan.get(tenant);
        if (prev != null && prev.plusSeconds(cooldownSeconds).isAfter(now)) {
            throw ApiAccessException.tooMany("A scan just ran for this org. Try again in a minute.");
        }
        lastScan.put(tenant, now);
        var proposal = mapper.propose(tenant, scanner.scan(crm));
        // Keep the live approved pack; store the proposal beside it.
        packs.saveProposal(proposal);
        return proposal;
    }

    /** The pending proposal if there is one, otherwise the live pack. */
    public DomainPack current(String tenant) {
        return packs.findProposal(tenant).or(() -> packs.find(tenant)).orElseThrow(() -> new SetupRequiredException(tenant));
    }

    /**
     * Approve the stored proposal, optionally with the admin's edits. An edit can add masking but never remove
     * what the scan decided to mask, and it must be for this org.
     */
    public DomainPack approve(String tenant, DomainPack edited) {
        var proposal = packs.findProposal(tenant).or(() -> packs.find(tenant)).orElseThrow(() -> new SetupRequiredException(tenant));
        var base = edited != null ? edited : proposal;
        if (!tenant.equals(base.tenantId())) throw new IllegalArgumentException("Pack belongs to another tenant.");
        var masked = new LinkedHashSet<String>(proposal.maskedFields());
        if (base.maskedFields() != null) masked.addAll(base.maskedFields());
        var approved = new DomainPack(base.tenantId(), base.domain(), base.confidence(), DomainPack.Status.APPROVED,
                base.customer(), base.holdings(), base.timeline(), masked, base.layout(), base.evidence());
        packs.save(approved);
        packs.clearProposal(tenant);
        return approved;
    }
}
