package com.orisonworks.fieldsync.repo;

import com.orisonworks.fieldsync.domain.KycRecord;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KycRecordRepository extends JpaRepository<KycRecord, UUID> {
}
