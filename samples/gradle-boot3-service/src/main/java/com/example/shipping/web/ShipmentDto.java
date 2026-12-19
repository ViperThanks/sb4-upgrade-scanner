package com.example.shipping.web;

import java.time.Instant;

public record ShipmentDto(Long id, String reference, String status, Instant createdAt) {
}
