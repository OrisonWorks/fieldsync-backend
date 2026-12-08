package com.orisonworks.fieldsync.web;

import com.orisonworks.fieldsync.config.AgentKeyInterceptor;
import com.orisonworks.fieldsync.repo.AgentRepository;
import com.orisonworks.fieldsync.service.ProofService;
import com.orisonworks.fieldsync.web.dto.ProofSummary;
import com.orisonworks.fieldsync.web.dto.ProofView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/proofs")
@Tag(name = "Proofs (public)")
@SecurityRequirements
public class ProofController {
    private final ProofService proofs;
    private final AgentRepository agents;

    public ProofController(ProofService proofs, AgentRepository agents) {
        this.proofs = proofs;
        this.agents = agents;
    }

    @GetMapping("/{hash}")
    @Operation(summary = "Verify a batch proof",
            description = "Public. Re-hashes the stored canonical payload and, if anchored, reads the hash back from NEAR Social. "
                    + "Personal data in the payload is redacted unless X-Agent-Key belongs to the submitting agent.")
    public ProofView verify(@PathVariable String hash,
                            @Parameter(description = "Optional: the submitting agent's key reveals the unredacted payload")
                            @RequestHeader(value = AgentKeyInterceptor.HEADER, required = false) String agentKey) {
        String caller = agentKey == null || agentKey.isBlank() ? null
                : agents.findByApiKeyAndActiveTrue(agentKey.trim()).map(a -> a.id).orElse(null);
        return proofs.verify(hash, caller).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No proof with hash " + hash));
    }

    @GetMapping
    @Operation(summary = "Latest 50 proofs")
    public List<ProofSummary> recent() {
        return proofs.recent();
    }
}
