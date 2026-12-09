package com.c360.security;

import com.c360.config.ZohoProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Asks Zoho who owns a token: GET /users?type=CurrentUser and GET /org with that token.
 * Zoho rejects forged or expired tokens, so a Caller only exists for a real, active user of a real org.
 * Results are cached for a few minutes under a hash of the token, so most requests cost no extra Zoho call.
 */
@Component
public class ZohoCallerVerifier implements CallerVerifier {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ZohoCallerVerifier.class);
    static final Duration TTL = Duration.ofMinutes(5);
    static final int MAX_CACHED = 10_000;

    private record Entry(Caller caller, Instant expires) {}

    private final RestClient http;
    private final Map<String, Entry> cache = new ConcurrentHashMap<>();

    public ZohoCallerVerifier(ZohoProperties props, RestClient.Builder builder) {
        this.http = builder.baseUrl(props.apiBase()).build();
    }

    @Override
    public Caller verify(String token) {
        if (token == null || token.isBlank() || token.length() > 512) throw ApiAccessException.unauthorized("Sign in to Zoho CRM first.");
        var key = sha256(token);
        var hit = cache.get(key);
        if (hit != null && hit.expires().isAfter(Instant.now())) return hit.caller();

        var caller = ask(token);
        if (cache.size() >= MAX_CACHED) cache.clear();   // crude bound; entries are cheap to rebuild
        cache.put(key, new Entry(caller, Instant.now().plus(TTL)));
        return caller;
    }

    @SuppressWarnings("unchecked")
    private Caller ask(String token) {
        try {
            Map<String, Object> users = get("/users?type=CurrentUser", token);
            Map<String, Object> org = get("/org", token);
            var user = first(users, "users");
            var o = first(org, "org");
            if (user == null || o == null || user.get("id") == null || o.get("id") == null) {
                throw ApiAccessException.unauthorized("Zoho did not confirm this user.");
            }
            if (!"active".equalsIgnoreCase(String.valueOf(user.get("status")))) {
                throw ApiAccessException.forbidden("This Zoho user is not active.");
            }
            var profile = user.get("profile") instanceof Map<?, ?> p ? String.valueOf(p.get("name")) : "";
            return new Caller(String.valueOf(o.get("id")), String.valueOf(user.get("id")),
                    "Administrator".equals(profile), token);
        } catch (RestClientException e) {
            log.info("Zoho rejected a caller token: {}", e.getClass().getSimpleName());   // never log the token
            throw ApiAccessException.unauthorized("Your Zoho sign-in could not be verified.");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> get(String uri, String token) {
        return http.get().uri(uri).header("Authorization", "Zoho-oauthtoken " + token).retrieve().body(Map.class);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> first(Map<String, Object> body, String key) {
        return body != null && body.get(key) instanceof List<?> l && !l.isEmpty() && l.getFirst() instanceof Map<?, ?> m
                ? (Map<String, Object>) m : null;
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
