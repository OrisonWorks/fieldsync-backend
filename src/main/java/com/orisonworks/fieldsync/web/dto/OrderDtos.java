package com.orisonworks.fieldsync.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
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

public final class OrderDtos {
    private OrderDtos() {
    }

    public enum PaymentMethod { CASH, MOBILE_MONEY, BANK_TRANSFER, CREDIT }

    public enum PaymentStatus { PAID, PARTIAL, UNPAID }

    public record OrderBatchRequest(@NotEmpty @Size(max = 500) List<OrderItem> items) {
    }

    public record OrderItem(
            @NotNull @Schema(description = "Generated on the device; the idempotency key") UUID clientOrderId,
            @NotBlank String agentId,
            @NotBlank String deviceId,
            @NotBlank String merchantId,
            @NotNull @Schema(description = "When the agent captured the order offline") Instant capturedAt,
            @Pattern(regexp = "[A-Z]{3}") @Schema(defaultValue = "ZMW") String currency,
            @NotEmpty @Size(max = 100) List<@Valid @NotNull LineItem> lineItems,
            @NotNull @Valid Payment payment) implements BatchItem {

        @Override
        @JsonIgnore
        public UUID clientId() {
            return clientOrderId;
        }

        @Override
        @JsonIgnore
        public Instant capturedTime() {
            return capturedAt;
        }
    }

    public record LineItem(@NotBlank String sku, @NotBlank String description, @Positive int quantity,
                           @NotNull @DecimalMin("0.00") BigDecimal unitPrice) {
    }

    public record Payment(@NotNull PaymentMethod method, @NotNull PaymentStatus status,
                          @NotNull @DecimalMin("0.00") BigDecimal amount,
                          @Schema(description = "e.g. mobile-money transaction ID") String reference) {
    }

    public record OrderView(UUID clientOrderId, String agentId, String deviceId, String merchantId, Instant capturedAt,
                            Instant receivedAt, String currency, BigDecimal totalAmount, List<LineItem> lineItems,
                            Payment payment, String proofHash) {
    }

    public record DeltaSyncResponse(String agentId, Instant since, Instant serverTime,
                                    @Schema(description = "Pass as `since` on the next sync") Instant nextSince,
                                    boolean hasMore, int count, List<OrderView> orders) {
    }
}
