package com.example.orders.repository;

import org.springframework.data.jpa.repository.JpaRepository;

/** Plain Spring Data repository — nothing to change for Boot 4. */
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
}
