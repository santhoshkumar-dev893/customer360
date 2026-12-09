package com.c360.pack;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

@Component
public class InMemoryPackStore implements PackStore {
    private final Map<String, DomainPack> packs = new ConcurrentHashMap<>();

    @Override public Optional<DomainPack> find(String tenantId) { return Optional.ofNullable(packs.get(tenantId)); }
    @Override public void save(DomainPack pack) { packs.put(pack.tenantId(), pack); }
}
