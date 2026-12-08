package com.orisonworks.fieldsync.web;

import com.orisonworks.fieldsync.config.AgentKeyInterceptor;
import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.service.CollectionService;
import com.orisonworks.fieldsync.service.ProofService;
import com.orisonworks.fieldsync.web.dto.BatchResponse;
import com.orisonworks.fieldsync.web.dto.CollectionDtos.CollectionBatchRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/collections")
@Tag(name = "Loan collections")
public class CollectionController {
    private final CollectionService collections;
    private final ProofService proofs;

    public CollectionController(CollectionService collections, ProofService proofs) {
        this.collections = collections;
        this.proofs = proofs;
    }

    @PostMapping("/batch")
    @Operation(summary = "Upload offline loan repayment records", description = "Idempotent on clientRecordId; non-cash repayments need a receiptNo.")
    public BatchResponse batch(@Parameter(hidden = true) @RequestAttribute(AgentKeyInterceptor.AGENT_ATTR) Agent agent,
                               @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(name = "AG-001 demo", value = ApiExamples.COLLECTION_BATCH)))
                               @Valid @RequestBody CollectionBatchRequest request) {
        return proofs.respond(collections.submit(agent, request.items()));
    }
}
