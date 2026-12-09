package com.c360.web;

import com.c360.engine.Customer360Engine;
import com.c360.model.Customer360;
import com.c360.pack.DomainPack;
import com.c360.setup.SetupService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tenant = the Zoho org ID. TODO before launch: derive it from a verified token, never trust the path alone,
 * and restrict the setup endpoints to org admins.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenant}")
public class Customer360Controller {
    private final Customer360Engine engine;
    private final SetupService setup;

    public Customer360Controller(Customer360Engine engine, SetupService setup) {
        this.engine = engine; this.setup = setup;
    }

    @GetMapping("/customers/{id}/360")
    public Customer360 customer(@PathVariable String tenant, @PathVariable String id) {
        return engine.build(tenant, id);
    }

    @GetMapping("/ui-config")
    public Map<String, Object> uiConfig(@PathVariable String tenant) {
        return engine.approvedPack(tenant).layout();
    }

    @PostMapping("/setup/scan")
    public DomainPack scan(@PathVariable String tenant) {
        return setup.scan(tenant);
    }

    @GetMapping("/setup/pack")
    public DomainPack pack(@PathVariable String tenant) {
        return setup.current(tenant);
    }

    @PostMapping("/setup/approve")
    public DomainPack approve(@PathVariable String tenant, @RequestBody(required = false) DomainPack edited) {
        return setup.approve(tenant, edited);
    }
}
