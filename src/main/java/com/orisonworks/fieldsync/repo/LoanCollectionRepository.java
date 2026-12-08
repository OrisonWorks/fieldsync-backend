package com.orisonworks.fieldsync.repo;

import com.orisonworks.fieldsync.domain.LoanCollection;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanCollectionRepository extends JpaRepository<LoanCollection, UUID> {
}
