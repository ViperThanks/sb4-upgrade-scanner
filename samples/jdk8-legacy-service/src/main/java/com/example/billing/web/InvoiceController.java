package com.example.billing.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.serializer.SerializerFeature;
import com.example.billing.model.Invoice;
import com.example.billing.service.InvoiceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

@RestController
@RequestMapping("/invoices")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final SimpleDateFormat timestamp = new SimpleDateFormat("yyyyMMddHHmmss", Locale.CHINA);

    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    @GetMapping("/{id}")
    public String invoice(@PathVariable long id) throws Exception {
        Invoice invoice = new Invoice();
        invoice.setNumber("INV-" + id);
        invoice.setIssuedOn(new Date());
        return JSON.toJSONString(invoice, SerializerFeature.WriteMapNullValue) + timestamp.format(new Date()) + invoiceService.render(id);
    }
}
