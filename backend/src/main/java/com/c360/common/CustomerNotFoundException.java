package com.c360.common;

public class CustomerNotFoundException extends RuntimeException {
    public CustomerNotFoundException(String id) { super("Customer not found: " + id); }
}
