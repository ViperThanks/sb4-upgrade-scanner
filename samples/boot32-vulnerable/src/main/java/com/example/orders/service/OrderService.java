package com.example.orders.service;

import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.SimpleDateFormat;

@Service
public class OrderService {

    private static final ThreadLocal<SimpleDateFormat> STAMP = ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyyMMdd"));
    private static final InheritableThreadLocal<String> TENANT = new InheritableThreadLocal<>();
    private static final SimpleDateFormat LEGACY_DATE = new SimpleDateFormat("dd/MM/yyyy");

    private final DataSource dataSource;

    public OrderService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public String render(long id) {
        TENANT.set("tenant-" + id);
        MDC.put("orderId", String.valueOf(id));
        return load(id) + " " + STAMP.get().format(new java.util.Date()) + " " + LEGACY_DATE.format(new java.util.Date());
    }

    public synchronized String load(long id) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("select status from orders where id = ?")) {
            statement.setLong(1, id);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getString(1) : "missing";
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public String snapshot() {
        synchronized (this) {
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return "snapshot";
        }
    }
}
