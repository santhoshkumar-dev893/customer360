package com.c360.zoho;

import com.c360.config.ZohoProperties;
import com.c360.security.Caller;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Gives each request a CRM client that reads with the CALLER's own Zoho token, so a user only ever sees
 * what Zoho already lets them see, in their own org. The server's refresh token is used only for the
 * local developer (dev mode).
 */
@Component
public class CrmClients {
    private final RestClient http;
    private final ZohoTokenService serverToken;

    public CrmClients(ZohoProperties props, RestClient.Builder builder, ZohoTokenService serverToken) {
        this.http = builder.baseUrl(props.apiBase()).build();
        this.serverToken = serverToken;
    }

    public CrmClient forCaller(Caller caller) {
        if (caller.isLocalDev()) return new ZohoCrmClient(http, serverToken::current);
        var token = caller.zohoToken();
        return new ZohoCrmClient(http, () -> token);
    }
}
