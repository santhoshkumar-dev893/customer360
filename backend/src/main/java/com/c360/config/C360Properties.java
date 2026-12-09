package com.c360.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "c360")
public record C360Properties(
        List<String> allowedOrigins,   // widget origins allowed by CORS
        String defaultDomain,          // used when the scan finds no domain
        int timeoutSeconds,            // longest wait for holdings / timeline
        boolean devMode,               // local development only, see DevAccess
        String devOrg,                 // the org id dev mode acts for
        int scanCooldownSeconds,       // minimum gap between two scans of one org
        int maxTenants) {              // how many orgs' packs the store keeps

    public C360Properties {
        if (scanCooldownSeconds <= 0) scanCooldownSeconds = 60;
        if (maxTenants <= 0) maxTenants = 1000;
    }

    /** Defaults with dev mode off, for tests. */
    public static C360Properties of(List<String> allowedOrigins, String defaultDomain, int timeoutSeconds) {
        return new C360Properties(allowedOrigins, defaultDomain, timeoutSeconds, false, null, 60, 1000);
    }
}
