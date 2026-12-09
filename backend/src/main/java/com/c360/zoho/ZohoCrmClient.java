package com.c360.zoho;

import com.c360.config.ZohoProperties;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ZohoCrmClient implements CrmClient {
    private final RestClient http;
    private final ZohoTokenService tokens;

    public ZohoCrmClient(ZohoProperties props, RestClient.Builder builder, ZohoTokenService tokens) {
        this.http = builder.baseUrl(props.apiBase()).build();
        this.tokens = tokens;
    }

    @Override
    public Optional<Map<String, Object>> getRecord(String module, String id, String fields) {
        return fetch("data", "/{module}/{id}?fields={fields}", module, id, fields).stream().findFirst();
    }

    @Override
    public List<Map<String, Object>> related(String module, String id, String relatedList, String fields) {
        return fetch("data", "/{module}/{id}/{related}?fields={fields}&per_page=50", module, id, relatedList, fields);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> byLookup(String module, String lookupField, String id, String fields, int limit) {
        // Names come from org metadata and ids from Zoho; check both before they go into a query.
        for (var name : (module + "," + lookupField + "," + fields).split(",")) {
            if (!name.matches("[A-Za-z][A-Za-z0-9_]*")) throw new IllegalArgumentException("Bad field or module name: " + name);
        }
        if (!id.matches("\\d{1,25}")) throw new IllegalArgumentException("Bad record id");
        var query = "select " + fields + " from " + module + " where " + lookupField + " = '" + id + "' limit " + limit;
        Map<String, Object> body = http.post().uri("/coql")
                .header("Authorization", "Zoho-oauthtoken " + tokens.current())
                .body(Map.of("select_query", query))
                .retrieve()
                .body(Map.class);           // 204 when nothing matches
        if (body == null || !(body.get("data") instanceof List<?> list)) return List.of();
        return (List<Map<String, Object>>) list;
    }

    @Override
    public List<Map<String, Object>> modules() {
        return fetch("modules", "/settings/modules");
    }

    @Override
    public List<Map<String, Object>> fields(String module) {
        return fetch("fields", "/settings/fields?module={module}&type=used", module);
    }

    @Override
    public List<Map<String, Object>> relatedLists(String module) {
        return fetch("related_lists", "/settings/related_lists?module={module}", module);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> fetch(String key, String uri, Object... vars) {
        Map<String, Object> body = http.get().uri(uri, vars)
                .header("Authorization", "Zoho-oauthtoken " + tokens.current())
                .retrieve()
                .body(Map.class);           // Zoho returns 204 (null body) when nothing is found
        if (body == null || !(body.get(key) instanceof List<?> list)) return List.of();
        return (List<Map<String, Object>>) list;
    }
}
