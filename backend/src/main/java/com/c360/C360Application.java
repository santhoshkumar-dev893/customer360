package com.c360;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class C360Application {
    public static void main(String[] args) {
        SpringApplication.run(C360Application.class, args);
    }
}
