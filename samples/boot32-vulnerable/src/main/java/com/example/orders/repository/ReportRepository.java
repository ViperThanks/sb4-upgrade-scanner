package com.example.orders.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Session;
import org.springframework.stereotype.Repository;

@Repository
public class ReportRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public void vacuum() {
        entityManager.unwrap(Session.class).doWork(connection -> connection.createStatement().execute("vacuum orders"));
    }

    public org.hibernate.Query<?> legacyQuery() {
        return entityManager.unwrap(Session.class).createQuery("select o from OrderEntity o", org.hibernate.Query.class);
    }
}
