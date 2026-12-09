package com.c360.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Runs before every /api/** call. The caller must send their Zoho token as "Authorization: Zoho-oauthtoken ..."
 * (the Zoho CRM connection adds it). The verified Caller is stored on the request for the controller.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final CallerVerifier verifier;
    private final DevAccess dev;

    public AuthInterceptor(CallerVerifier verifier, DevAccess dev) {
        this.verifier = verifier; this.dev = dev;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (CorsUtils.isPreFlightRequest(request)) return true;
        var token = token(request.getHeader("Authorization"));
        Caller caller;
        if (token == null) {
            caller = dev.callerFor(request);
            if (caller == null) throw ApiAccessException.unauthorized("Sign in to Zoho CRM first.");
        } else {
            caller = verifier.verify(token);
        }
        request.setAttribute(Caller.ATTRIBUTE, caller);
        return true;
    }

    static String token(String header) {
        if (header == null) return null;
        for (var scheme : new String[] {"Zoho-oauthtoken ", "Bearer "}) {
            if (header.regionMatches(true, 0, scheme, 0, scheme.length())) {
                var t = header.substring(scheme.length()).trim();
                return t.isEmpty() ? null : t;
            }
        }
        return null;
    }
}
