package com.c360.security;

/**
 * Who is calling the API. Built only from what Zoho confirms about the caller's token, never from the request.
 * zohoToken is null only for the local developer caller (see DevAccess).
 */
public record Caller(String orgId, String userId, boolean admin, String zohoToken) {
    public static final String ATTRIBUTE = "c360.caller";

    public boolean isLocalDev() { return zohoToken == null; }

    @Override
    public String toString() {   // never print the token
        return "Caller[org=" + orgId + ", user=" + userId + ", admin=" + admin + "]";
    }
}
