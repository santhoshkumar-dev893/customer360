package com.c360.pack;

import java.util.Optional;

/** Per-tenant storage for domain packs. Next step: back it with Catalyst NoSQL. */
public interface PackStore {
    Optional<DomainPack> find(String tenantId);
    void save(DomainPack pack);
}
