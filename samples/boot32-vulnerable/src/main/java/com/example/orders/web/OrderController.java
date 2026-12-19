package com.example.orders.web;

import com.example.orders.service.OrderService;
import com.fasterxml.jackson.core.JsonProcessingException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping("/{id}")
    public String order(@PathVariable Long id) throws JsonProcessingException {
        return orderService.render(id);
    }

    @GetMapping("/{id}/dto")
    public OrderDto dto(@PathVariable Long id) {
        return new OrderDto(id, orderService.render(id), java.time.Instant.now());
    }
}
