package com.example.orders.web;

import com.example.orders.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderControllerIT {

    @MockBean
    private OrderService orderService;

    @Autowired
    private TestRestTemplate rest;

    @Test
    void returnsOrder() {
        assertThat(rest.getForObject("/api/orders/7", String.class)).isNotNull();
    }
}
