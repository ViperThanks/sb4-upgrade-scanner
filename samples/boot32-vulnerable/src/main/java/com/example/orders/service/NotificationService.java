package com.example.orders.service;

import org.springframework.stereotype.Service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class NotificationService {

    private final ExecutorService pool = Executors.newFixedThreadPool(8);

    public void notifyAsync(long orderId) {
        pool.submit(() -> deliver(orderId));
    }

    private String deliver(long orderId) {
        return "notified:" + orderId;
    }
}
