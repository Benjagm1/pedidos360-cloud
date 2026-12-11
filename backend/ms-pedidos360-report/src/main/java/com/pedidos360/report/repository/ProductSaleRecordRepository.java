package com.pedidos360.report.repository;

import com.pedidos360.report.model.ProductSaleRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ProductSaleRecordRepository extends JpaRepository<ProductSaleRecord, Long> {

    void deleteByOrderId(Long orderId);

    List<ProductSaleRecord> findByRecordedAtGreaterThanEqual(Instant from);
}
