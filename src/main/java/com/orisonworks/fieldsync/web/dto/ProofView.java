package com.orisonworks.fieldsync.web.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record ProofView(
        String hash, String kind, UUID batchId, String agentId, int itemCount, Instant createdAt,
        @Schema(description = "SHA-256 of the stored canonical payload equals `hash` (database not tampered with)") boolean integrityOk,
        boolean anchored, String network, String signer, String txHash, String explorerUrl, Instant anchoredAt,
        @Schema(description = "Value NEAR Social holds at <signer>/proofs/<hash>, read live") String onChainValue,
        @Schema(description = "NEAR Social holds this hash for the signer") Boolean onChainMatch,
        @Schema(description = "Personal fields (names, NRC, phone, date of birth, address, GPS, photo) are hidden unless "
                + "the X-Agent-Key belongs to the agent who submitted the batch. integrityOk is always computed on the full payload.")
        boolean payloadRedacted,
        JsonNode payload) {
}
