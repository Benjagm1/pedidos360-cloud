package com.pedidos360.audit.service;

import com.pedidos360.audit.dto.AuditRecordDTO;
import com.pedidos360.audit.model.AuditRecord;
import com.pedidos360.audit.repository.AuditRecordRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class AuditQueryService {

    private final AuditRecordRepository auditRecordRepository;

    public AuditQueryService(AuditRecordRepository auditRecordRepository) {
        this.auditRecordRepository = auditRecordRepository;
    }

    @Transactional(readOnly = true)
    public List<AuditRecordDTO> search(
            String actorEmail,
            Long orderId,
            String action,
            Instant from,
            Instant to
    ) {
        Specification<AuditRecord> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (actorEmail != null && !actorEmail.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("actorEmail")),
                        "%" + actorEmail.trim().toLowerCase(Locale.ROOT) + "%"));
            }
            if (orderId != null) {
                predicates.add(cb.equal(root.get("orderId"), orderId));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("action")),
                        "%" + action.trim().toLowerCase(Locale.ROOT) + "%"));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), to));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return auditRecordRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "timestamp"))
                .stream()
                .map(AuditRecordDTO::from)
                .toList();
    }
}
