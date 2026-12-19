package com.example.shipping;

import java.time.Instant;
import java.util.List;

import com.example.shipping.service.ShipmentService;
import com.example.shipping.web.ShipmentDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ShippingApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ShipmentService shipmentService;

    @Test
    void listShipmentsByStatus() throws Exception {
        given(shipmentService.search(eq("IN_TRANSIT"), eq(null)))
                .willReturn(List.of(new ShipmentDto(7L, "SHP-0007", "IN_TRANSIT", Instant.now())));
        mockMvc.perform(get("/api/shipments").param("status", "IN_TRANSIT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reference").value("SHP-0007"));
    }
}
