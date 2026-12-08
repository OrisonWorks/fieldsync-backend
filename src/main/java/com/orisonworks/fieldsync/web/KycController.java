package com.orisonworks.fieldsync.web;

import com.orisonworks.fieldsync.config.AgentKeyInterceptor;
import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.service.KycService;
import com.orisonworks.fieldsync.service.ProofService;
import com.orisonworks.fieldsync.web.dto.BatchResponse;
import com.orisonworks.fieldsync.web.dto.KycDtos.KycBatchRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/kyc")
@Tag(name = "Field KYC")
public class KycController {
    private final KycService kyc;
    private final ProofService proofs;

    public KycController(KycService kyc, ProofService proofs) {
        this.kyc = kyc;
        this.proofs = proofs;
    }

    @PostMapping("/batch")
    @Operation(summary = "Upload field-collected KYC records", description = "Idempotent on clientRecordId. Accepted records are stored as PENDING_REVIEW.")
    public BatchResponse batch(@Parameter(hidden = true) @RequestAttribute(AgentKeyInterceptor.AGENT_ATTR) Agent agent,
                               @Valid @RequestBody KycBatchRequest request) {
        return proofs.respond(kyc.submit(agent, request.items()));
    }
}
