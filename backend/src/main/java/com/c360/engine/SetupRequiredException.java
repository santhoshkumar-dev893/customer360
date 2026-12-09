package com.c360.engine;

public class SetupRequiredException extends RuntimeException {
    public SetupRequiredException(String tenant) {
        super("Customer 360 is not set up for this org yet. An admin needs to run the setup scan and approve it. Tenant: " + tenant);
    }
}
