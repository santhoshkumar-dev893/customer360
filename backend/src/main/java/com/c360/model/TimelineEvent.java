package com.c360.model;

public record TimelineEvent(
        String at,          // ISO-8601 timestamp from CRM
        String channel,     // CALL, MEETING, CASE
        String kind,
        String summary) {}
