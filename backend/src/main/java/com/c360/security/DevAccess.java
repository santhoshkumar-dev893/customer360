package com.c360.security;

import com.c360.config.C360Properties;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;
import org.springframework.stereotype.Component;

/**
 * Local development only: lets scan.sh and preview.html call the engine on your own machine without a Zoho
 * sign-in, using the server's own refresh token. Off unless C360_DEV_MODE=true, only for requests from this
 * machine (127.0.0.1 / ::1) that did not pass through a proxy, and the app refuses to start with it on Catalyst.
 */
@Component
public class DevAccess {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DevAccess.class);
    private final boolean enabled;
    private final String devOrg;

    public DevAccess(C360Properties props) {
        this.enabled = props.devMode();
        this.devOrg = props.devOrg();
        if (enabled) {
            if (System.getenv("X_ZOHO_CATALYST_LISTEN_PORT") != null) {
                throw new IllegalStateException("C360_DEV_MODE must not be on in Catalyst. Remove it from app-config.json.");
            }
            if (devOrg == null || devOrg.isBlank()) throw new IllegalStateException("C360_DEV_MODE needs C360_DEV_ORG (your CRM org id).");
            log.warn("DEV MODE: requests from this machine without a Zoho token act as an admin of org {}.", devOrg);
        }
    }

    /** The local developer, if this request may act as one; otherwise null. */
    public Caller callerFor(HttpServletRequest request) {
        if (!enabled || request.getHeader("X-Forwarded-For") != null || request.getHeader("Forwarded") != null) return null;
        try {
            if (!InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress()) return null;
        } catch (Exception e) {
            return null;
        }
        return new Caller(devOrg, "local-dev", true, null);
    }
}
