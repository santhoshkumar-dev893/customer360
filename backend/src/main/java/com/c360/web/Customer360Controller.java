package com.c360.web;

import com.c360.engine.Customer360Engine;
import com.c360.model.Customer360;
import com.c360.pack.DomainPack;
import com.c360.security.ApiAccessException;
import com.c360.security.Caller;
import com.c360.setup.SetupService;
import com.c360.zoho.CrmClients;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tenant = the Zoho org ID. The org in the URL must be the org Zoho confirmed for the caller's token
 * (AuthInterceptor), and setup is for that org's CRM administrators only.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenant}")
public class Customer360Controller {
    private final Customer360Engine engine;
    private final SetupService setup;
    private final CrmClients crm;

    public Customer360Controller(Customer360Engine engine, SetupService setup, CrmClients crm) {
        this.engine = engine; this.setup = setup; this.crm = crm;
    }

    @GetMapping("/customers/{id}/360")
    public Customer360 customer(@PathVariable String tenant, @PathVariable String id,
                                @RequestAttribute(Caller.ATTRIBUTE) Caller caller) {
        ownOrg(tenant, caller);
        if (!id.matches("\\d{1,25}")) throw new IllegalArgumentException("Bad record id");
        return engine.build(tenant, id, crm.forCaller(caller));
    }

    @GetMapping("/ui-config")
    public Map<String, Object> uiConfig(@PathVariable String tenant, @RequestAttribute(Caller.ATTRIBUTE) Caller caller) {
        ownOrg(tenant, caller);
        return engine.approvedPack(tenant).layout();
    }

    @PostMapping("/setup/scan")
    public DomainPack scan(@PathVariable String tenant, @RequestAttribute(Caller.ATTRIBUTE) Caller caller) {
        admin(tenant, caller);
        return setup.scan(tenant, crm.forCaller(caller));
    }

    @GetMapping("/setup/pack")
    public DomainPack pack(@PathVariable String tenant, @RequestAttribute(Caller.ATTRIBUTE) Caller caller) {
        admin(tenant, caller);
        return setup.current(tenant);
    }

    @PostMapping("/setup/approve")
    public DomainPack approve(@PathVariable String tenant, @RequestBody(required = false) DomainPack edited,
                              @RequestAttribute(Caller.ATTRIBUTE) Caller caller) {
        admin(tenant, caller);
        return setup.approve(tenant, edited);
    }

    private static void ownOrg(String tenant, Caller caller) {
        if (!tenant.equals(caller.orgId())) throw ApiAccessException.forbidden("This org is not yours.");
    }

    private static void admin(String tenant, Caller caller) {
        ownOrg(tenant, caller);
        if (!caller.admin()) throw ApiAccessException.forbidden("Only a CRM administrator can change Customer 360 setup.");
    }
}
