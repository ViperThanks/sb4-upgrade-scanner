package com.example.orders.repository;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Type;

@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    private Long id;

    private String status;

    @Type(type = "json")
    private String payload;

    public Long getId() {
        return id;
    }

    public String getStatus() {
        return status;
    }

    public String getPayload() {
        return payload;
    }
}
