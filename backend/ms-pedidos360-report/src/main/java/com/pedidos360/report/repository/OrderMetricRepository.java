package com.pedidos360.report.repository;

import com.pedidos360.report.model.OrderMetric;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface OrderMetricRepository extends JpaRepository<OrderMetric, Long> {

    List<OrderMetric> findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(Instant from);

    List<OrderMetric> findAllByOrderByCreatedAtAsc();
}
