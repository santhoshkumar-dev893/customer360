package com.c360.setup;

import com.c360.engine.SetupRequiredException;
import com.c360.pack.DomainPack;
import com.c360.pack.PackStore;
import org.springframework.stereotype.Service;

@Service
public class SetupService {
    private final SchemaScanner scanner;
    private final AutoMapper mapper;
    private final PackStore packs;

    public SetupService(SchemaScanner scanner, AutoMapper mapper, PackStore packs) {
        this.scanner = scanner; this.mapper = mapper; this.packs = packs;
    }

    /** Scan the org and store a proposal. An approved pack stays live until the new proposal is approved. */
    public DomainPack scan(String tenant) {
        var pack = mapper.propose(tenant, scanner.scan());
        packs.save(pack);
        return pack;
    }

    public DomainPack current(String tenant) {
        return packs.find(tenant).orElseThrow(() -> new SetupRequiredException(tenant));
    }

    /** Approve the stored proposal, optionally with the admin's edits. */
    public DomainPack approve(String tenant, DomainPack edited) {
        var base = edited != null ? edited : current(tenant);
        if (!tenant.equals(base.tenantId())) throw new IllegalArgumentException("Pack belongs to another tenant.");
        var approved = base.withStatus(DomainPack.Status.APPROVED);
        packs.save(approved);
        return approved;
    }
}
