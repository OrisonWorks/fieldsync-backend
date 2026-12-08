package com.orisonworks.fieldsync.service;

import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.web.dto.BatchItem;
import com.orisonworks.fieldsync.web.dto.ItemResult;
import com.orisonworks.fieldsync.web.dto.ItemStatus;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/** Splits a batch into accepted / duplicate / rejected items, validating each one on its own. */
@Component
public class BatchTriage {
    /** Device clocks drift; allow a little skew before calling a capture time "in the future". */
    static final Duration CLOCK_SKEW = Duration.ofMinutes(10);

    private final Validator validator;

    public BatchTriage(Validator validator) {
        this.validator = validator;
    }

    public record Result<T>(List<T> accepted, List<ItemResult> results) {
    }

    /**
     * @param existing    client IDs already stored server-side
     * @param extraChecks business rules beyond bean validation; returns error messages
     */
    public <T extends BatchItem> Result<T> triage(List<T> items, Agent agent, Set<UUID> existing, Function<T, List<String>> extraChecks) {
        List<T> accepted = new ArrayList<>();
        List<ItemResult> results = new ArrayList<>();
        Set<UUID> seen = new HashSet<>();
        Instant latestAllowed = Instant.now().plus(CLOCK_SKEW);
        for (T item : items) {
            if (item == null) {
                results.add(new ItemResult(null, ItemStatus.REJECTED, List.of("item: must not be null")));
                continue;
            }
            UUID id = item.clientId();
            if (id != null && (existing.contains(id) || seen.contains(id))) {
                results.add(new ItemResult(id, ItemStatus.DUPLICATE, List.of()));
                continue;
            }
            List<String> errors = new ArrayList<>();
            for (ConstraintViolation<T> v : validator.validate(item)) errors.add(v.getPropertyPath() + ": " + v.getMessage());
            if (item.agentId() != null && !Objects.equals(item.agentId(), agent.id)) {
                errors.add("agentId: does not match the X-Agent-Key (" + agent.id + ")");
            }
            if (item.capturedTime() != null && item.capturedTime().isAfter(latestAllowed)) {
                errors.add("capturedAt: is in the future");
            }
            if (errors.isEmpty()) errors.addAll(extraChecks.apply(item));
            errors.sort(null);
            if (errors.isEmpty()) {
                seen.add(id);
                accepted.add(item);
                results.add(new ItemResult(id, ItemStatus.ACCEPTED, List.of()));
            } else {
                results.add(new ItemResult(id, ItemStatus.REJECTED, errors));
            }
        }
        return new Result<>(accepted, results);
    }

    public static Set<UUID> ids(List<? extends BatchItem> items) {
        Set<UUID> ids = new HashSet<>();
        for (BatchItem i : items) if (i != null && i.clientId() != null) ids.add(i.clientId());
        return ids;
    }
}
