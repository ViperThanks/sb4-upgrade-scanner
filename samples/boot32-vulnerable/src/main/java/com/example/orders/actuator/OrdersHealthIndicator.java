package com.example.orders.actuator;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

@Component
public class OrdersHealthIndicator implements HealthIndicator {

    @Override
    public Health health() {
        return Health.up().withDetail("queue", 0).build();
    }
}
