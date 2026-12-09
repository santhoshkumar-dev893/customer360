package com.c360.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "c360")
public record C360Properties(
        List<String> allowedOrigins,   // widget origins allowed by CORS
        String defaultDomain,          // used when an Account has no C360_Domain value
        int timeoutSeconds) {}
