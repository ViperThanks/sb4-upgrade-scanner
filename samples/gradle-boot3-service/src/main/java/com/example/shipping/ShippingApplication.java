package com.example.shipping;

import javax.annotation.PostConstruct;

import java.text.SimpleDateFormat;
import java.time.Instant;
import java.util.Date;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ShippingApplication {

    /** Shared parser from the JDK 8 days: mutable and not thread-safe. */
    private static final SimpleDateFormat LABEL_FORMAT = new SimpleDateFormat("yyyyMMdd");

    public static void main(String[] args) {
        SpringApplication.run(ShippingApplication.class, args);
    }

    @PostConstruct
    void warmUp() {
        System.out.println("shipping service up at " + LABEL_FORMAT.format(new Date()) + " / " + Instant.now());
    }
}
