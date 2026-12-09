package com.c360.security;

/** Turns a Zoho access token into a verified Caller, or throws ApiAccessException (401). */
public interface CallerVerifier {
    Caller verify(String zohoToken);
}
