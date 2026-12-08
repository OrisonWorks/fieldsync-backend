package com.orisonworks.fieldsync.repo;

import com.orisonworks.fieldsync.domain.FieldOrder;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FieldOrderRepository extends JpaRepository<FieldOrder, UUID> {
    List<FieldOrder> findByAgentIdAndReceivedAtAfterOrderByReceivedAtAsc(String agentId, Instant since, Pageable page);
}
