package com.orisonworks.fieldsync.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.orisonworks.fieldsync.domain.KycStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class KycDtos {
    private KycDtos() {
    }

    public record KycBatchRequest(@NotEmpty @Size(max = 500) List<KycItem> items) {
    }

    public record KycItem(
            @NotNull UUID clientRecordId,
            @NotBlank String agentId,
            @NotBlank String deviceId,
            @NotNull Instant capturedAt,
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Pattern(regexp = "\\d{6}/\\d{2}/\\d", message = "must be a Zambian NRC like 123456/10/1") String nrcNumber,
            @NotBlank @Pattern(regexp = "\\+?260\\d{9}", message = "must be a Zambian number like +260971234567") String phone,
            @NotNull @Past LocalDate dateOfBirth,
            @Size(max = 255) String address,
            @DecimalMin("-90") @DecimalMax("90") Double gpsLat,
            @DecimalMin("-180") @DecimalMax("180") Double gpsLng,
            @Schema(description = "Reference to the ID photo uploaded separately (e.g. object-storage key)") String idPhotoRef)
            implements BatchItem {

        @Override
        @JsonIgnore
        public UUID clientId() {
            return clientRecordId;
        }

        @Override
        @JsonIgnore
        public Instant capturedTime() {
            return capturedAt;
        }
    }

    public record KycView(UUID clientRecordId, String fullName, KycStatus status, Instant capturedAt, Instant receivedAt,
                          String proofHash) {
    }
}
