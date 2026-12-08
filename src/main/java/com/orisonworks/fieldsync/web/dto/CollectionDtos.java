package com.orisonworks.fieldsync.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CollectionDtos {
    private CollectionDtos() {
    }

    public enum CollectionMethod { CASH, MOBILE_MONEY, BANK_TRANSFER }

    public record CollectionBatchRequest(@NotEmpty @Size(max = 500) List<CollectionItem> items) {
    }

    public record CollectionItem(
            @NotNull UUID clientRecordId,
            @NotBlank String agentId,
            @NotBlank String deviceId,
            @NotNull Instant collectedAt,
            @NotBlank String loanAccountId,
            @NotBlank String borrowerName,
            @NotNull @Positive BigDecimal amount,
            @Pattern(regexp = "[A-Z]{3}") String currency,
            @NotNull CollectionMethod method,
            String receiptNo) implements BatchItem {

        @Override
        @JsonIgnore
        public UUID clientId() {
            return clientRecordId;
        }

        @Override
        @JsonIgnore
        public Instant capturedTime() {
            return collectedAt;
        }
    }
}
