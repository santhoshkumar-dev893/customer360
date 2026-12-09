package com.c360.zoho;

import com.c360.config.ZohoProperties;
import java.time.Instant;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

/** Exchanges the long-lived refresh token for short-lived access tokens and caches them. */
@Service
public class ZohoTokenService {
    private final ZohoProperties props;
    private final RestClient http;
    private String accessToken;
    private Instant expiresAt = Instant.EPOCH;

    public ZohoTokenService(ZohoProperties props, RestClient.Builder builder) {
        this.props = props;
        this.http = builder.baseUrl(props.accountsUrl()).build();
    }

    public synchronized String current() {
        if (props.refreshToken() == null || props.refreshToken().isBlank()) {
            throw new IllegalStateException("No server refresh token configured (only needed for local dev mode).");
        }
        if (accessToken == null || Instant.now().isAfter(expiresAt.minusSeconds(60))) {
            refresh();
        }
        return accessToken;
    }

    @SuppressWarnings("unchecked")
    private void refresh() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "refresh_token");
        form.add("client_id", props.clientId());
        form.add("client_secret", props.clientSecret());
        form.add("refresh_token", props.refreshToken());
        Map<String, Object> body = http.post().uri("/oauth/v2/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).retrieve().body(Map.class);
        if (body == null || body.get("access_token") == null) {
            throw new IllegalStateException("Zoho token refresh failed: " + (body == null ? "empty" : body.get("error")));
        }
        accessToken = (String) body.get("access_token");
        long ttl = ((Number) body.getOrDefault("expires_in", 3600)).longValue();
        expiresAt = Instant.now().plusSeconds(ttl);
    }
}
