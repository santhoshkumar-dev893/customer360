package com.c360.pack;

import java.util.Optional;

/** Per-tenant storage for domain packs. Next step: back it with Catalyst NoSQL. */
public interface PackStore {
    /** The live (approved) pack. */
    Optional<DomainPack> find(String tenantId);
    void save(DomainPack pack);

    /** A scan's proposal, waiting for an admin. Kept apart so a new scan never takes the live pack down. */
    Optional<DomainPack> findProposal(String tenantId);
    void saveProposal(DomainPack pack);
    void clearProposal(String tenantId);
}
