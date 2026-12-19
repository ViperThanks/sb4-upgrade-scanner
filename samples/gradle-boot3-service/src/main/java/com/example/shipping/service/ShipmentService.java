package com.example.shipping.service;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import com.example.shipping.repository.ShipmentEntity;
import com.example.shipping.repository.ShipmentRepository;
import com.example.shipping.web.ShipmentDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ShipmentService {

    private final ShipmentRepository repository;

    public ShipmentService(ShipmentRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ShipmentDto find(Long id) {
        return repository.findById(id).map(this::toDto).orElse(null);
    }

    @Transactional(readOnly = true)
    public List<ShipmentDto> search(String status, LocalDate since) {
        List<ShipmentDto> out = new ArrayList<>();
        for (ShipmentEntity entity : repository.findByStatus(status)) {
            out.add(toDto(entity));
        }
        SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd");
        String label = dayFormat.format(new Date());
        return out;
    }

    private ShipmentDto toDto(ShipmentEntity entity) {
        return new ShipmentDto(entity.getId(), entity.getReference(), entity.getStatus(), entity.getCreatedAt());
    }
}
