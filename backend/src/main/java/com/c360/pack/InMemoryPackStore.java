package com.c360.pack;

import com.c360.config.C360Properties;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Keeps packs in memory (lost on restart), with a cap on the number of orgs so memory cannot be filled. */
@Component
public class InMemoryPackStore implements PackStore {
    private final Map<String, DomainPack> live = new ConcurrentHashMap<>();
    private final Map<String, DomainPack> proposals = new ConcurrentHashMap<>();
    private final int maxTenants;

    @Autowired
    public InMemoryPackStore(C360Properties props) { this.maxTenants = props.maxTenants(); }

    public InMemoryPackStore() { this.maxTenants = 1000; }

    @Override public Optional<DomainPack> find(String tenantId) { return Optional.ofNullable(live.get(tenantId)); }
    @Override public Optional<DomainPack> findProposal(String tenantId) { return Optional.ofNullable(proposals.get(tenantId)); }
    @Override public void clearProposal(String tenantId) { proposals.remove(tenantId); }

    @Override public void save(DomainPack pack) {
        checkRoom(pack.tenantId());
        live.put(pack.tenantId(), pack);
    }

    @Override public void saveProposal(DomainPack pack) {
        checkRoom(pack.tenantId());
        proposals.put(pack.tenantId(), pack);
    }

    private void checkRoom(String tenantId) {
        if (!live.containsKey(tenantId) && !proposals.containsKey(tenantId) && live.size() + proposals.size() >= maxTenants) {
            throw new IllegalStateException("Pack store is full.");
        }
    }
}
