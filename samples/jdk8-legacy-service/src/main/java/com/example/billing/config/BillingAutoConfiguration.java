package com.example.billing.config;

import com.example.billing.service.PdfExportService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import javax.annotation.Resource;
import javax.sql.DataSource;
import java.text.SimpleDateFormat;
import java.util.Date;

@Configuration
public class BillingAutoConfiguration {

    /** Shared by every request; "synchronised" on paper only. */
    private static final SimpleDateFormat INVOICE_DATE = new SimpleDateFormat("dd/MM/yyyy");

    @Resource
    private DataSource dataSource;

    @Bean
    public PdfExportService pdfExportService() {
        return new PdfExportService();
    }

    @PostConstruct
    void warmUp() {
        System.out.println("billing started at " + INVOICE_DATE.format(new Date()));
    }

    @PreDestroy
    void shutDown() {
        System.out.println("billing stopped at " + INVOICE_DATE.format(new Date()));
    }
}
