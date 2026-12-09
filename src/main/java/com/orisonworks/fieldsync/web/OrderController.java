package com.orisonworks.fieldsync.web;

import com.orisonworks.fieldsync.config.AgentKeyInterceptor;
import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.service.OrderService;
import com.orisonworks.fieldsync.service.ProofService;
import com.orisonworks.fieldsync.web.dto.BatchResponse;
import com.orisonworks.fieldsync.web.dto.OrderDtos.DeltaSyncResponse;
import com.orisonworks.fieldsync.web.dto.OrderDtos.OrderBatchRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "FMCG order sync")
public class OrderController {
    private final OrderService orders;
    private final ProofService proofs;

    public OrderController(OrderService orders, ProofService proofs) {
        this.orders = orders;
        this.proofs = proofs;
    }

    @PostMapping("/batch")
    @Operation(summary = "Upload offline-captured orders",
            description = "Idempotent on clientOrderId: re-sending an order returns DUPLICATE. Each item is validated on its own.")
    public BatchResponse batch(@Parameter(hidden = true) @RequestAttribute(AgentKeyInterceptor.AGENT_ATTR) Agent agent,
                               @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(name = "AG-001 demo", value = ApiExamples.ORDER_BATCH)))
                               @Valid @RequestBody OrderBatchRequest request) {
        return proofs.respond(orders.submit(agent, request.items()));
    }

    @GetMapping
    @Operation(summary = "Delta sync: orders received after `since`",
            description = "`since` is compared with the server's receivedAt. Omit it for a full sync; then pass back `nextSince`.")
    public DeltaSyncResponse delta(@Parameter(hidden = true) @RequestAttribute(AgentKeyInterceptor.AGENT_ATTR) Agent agent,
                                   @RequestParam(required = false) String agentId,
                                   @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant since) {
        String id = agentId == null || agentId.isBlank() ? agent.id : agentId;
        if (!id.equals(agent.id)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Agents can only sync their own orders");
        return orders.delta(id, since);
    }
}
