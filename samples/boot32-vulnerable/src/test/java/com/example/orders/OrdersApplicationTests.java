package com.example.orders;

import com.example.orders.repository.ReportRepository;
import com.example.orders.service.NotificationService;
import com.example.orders.service.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class OrdersApplicationTests {

    @MockBean
    private OrderService orderService;

    @MockBean(name = "reportRepository")
    private ReportRepository reportRepository;

    @SpyBean
    private NotificationService notificationService;

    @Autowired
    private MockMvc mvc;

    @Test
    void contextLoads() throws Exception {
        mvc.perform(get("/api/orders/1")).andExpect(status().isOk()).andExpect(jsonPath("$.status").exists());
    }
}
