package com.example.orders.web;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;

/** Jackson annotations stay in com.fasterxml.jackson.annotation in Jackson 3 — this file is already clean. */
public record OrderDto(@JsonProperty("order_id") long id, String status, Instant updatedAt) {
}
