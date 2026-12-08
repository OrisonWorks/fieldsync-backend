package com.orisonworks.fieldsync.repo;

import com.orisonworks.fieldsync.domain.Agent;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgentRepository extends JpaRepository<Agent, String> {
    Optional<Agent> findByApiKeyAndActiveTrue(String apiKey);
}
