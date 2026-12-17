package com.lcdigital.datasentry.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(
    scanBasePackages = "com.lcdigital.datasentry",
    exclude = UserDetailsServiceAutoConfiguration.class
)
public class DataSentryApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(DataSentryApiApplication.class, args);
    }
}