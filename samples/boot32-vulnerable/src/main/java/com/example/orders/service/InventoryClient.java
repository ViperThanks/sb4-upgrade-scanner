package com.example.orders.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

@Service
public class InventoryClient {

    private final RestTemplate restTemplate = new RestTemplate();

    @Transactional
    public int stock(String sku) {
        try {
            String body = restTemplate.getForObject("https://inventory.example.com/stock/{sku}", String.class, sku);
            return parse(body).path("qty").asInt();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }

    private JsonNode parse(String body) throws JsonProcessingException {
        return null;
    }
}
