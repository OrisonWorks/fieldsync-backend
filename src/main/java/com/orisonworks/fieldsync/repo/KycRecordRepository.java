package com.orisonworks.fieldsync.repo;

import com.orisonworks.fieldsync.domain.KycRecord;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KycRecordRepository extends JpaRepository<KycRecord, UUID> {
    List<KycRecord> findTop200ByAgentIdOrderByReceivedAtDesc(String agentId);
}
