package com.c360.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Server-side Zoho OAuth settings. Values come from environment variables / Catalyst secrets. */
@ConfigurationProperties(prefix = "zoho")
public record ZohoProperties(
        String accountsUrl,   // https://accounts.zoho.in  (India DC)
        String apiBase,       // https://www.zohoapis.in/crm/v8
        String clientId,
        String clientSecret,
        String refreshToken) {}
