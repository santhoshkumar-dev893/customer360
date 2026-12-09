package com.c360.model;

public record CustomerProfile(
        String id, String displayName, String organisation, String segment,
        String email, String phone) {}
