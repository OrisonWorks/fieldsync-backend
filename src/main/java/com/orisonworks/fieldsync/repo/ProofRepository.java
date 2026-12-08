package com.orisonworks.fieldsync.repo;

import com.orisonworks.fieldsync.domain.Proof;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProofRepository extends JpaRepository<Proof, String> {
    List<Proof> findTop50ByOrderByCreatedAtDesc();
}
