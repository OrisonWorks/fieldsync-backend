package com.orisonworks.fieldsync.web;

import com.orisonworks.fieldsync.config.AgentKeyInterceptor;
import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.domain.Merchant;
import com.orisonworks.fieldsync.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reference data")
public class ReferenceController {
    private final OrderService orders;

    public ReferenceController(OrderService orders) {
        this.orders = orders;
    }

    @GetMapping("/agents/me")
    @Operation(summary = "The agent behind the X-Agent-Key")
    public Map<String, String> me(@Parameter(hidden = true) @RequestAttribute(AgentKeyInterceptor.AGENT_ATTR) Agent agent) {
        return Map.of("id", agent.id, "name", agent.name, "region", agent.region);
    }

    @GetMapping("/merchants")
    @Operation(summary = "Merchant list for the device's offline cache")
    public List<Merchant> merchants() {
        return orders.merchants();
    }
}
