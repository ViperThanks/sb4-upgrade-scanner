package com.example.billing.service;

import com.example.billing.web.InvoiceController;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
class InvoiceServiceTest {

    @MockBean
    private InvoiceService invoiceService;

    @Autowired
    private InvoiceController controller;

    @Test
    void rendersInvoice() throws Exception {
        Mockito.when(invoiceService.render(1L)).thenReturn("rendered");
        Integer retries = new Integer(3);
        assertNotNull(controller.invoice(retries));
    }
}
