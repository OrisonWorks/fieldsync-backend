package com.orisonworks.fieldsync.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.orisonworks.fieldsync.domain.Proof;
import com.orisonworks.fieldsync.proof.AnchorReceipt;
import com.orisonworks.fieldsync.proof.CanonicalJson;
import com.orisonworks.fieldsync.proof.NearProperties;
import com.orisonworks.fieldsync.proof.ProofAnchorService;
import com.orisonworks.fieldsync.repo.ProofRepository;
import com.orisonworks.fieldsync.web.dto.BatchResponse;
import com.orisonworks.fieldsync.web.dto.ItemResult;
import com.orisonworks.fieldsync.web.dto.ItemStatus;
import com.orisonworks.fieldsync.web.dto.ProofSummary;
import com.orisonworks.fieldsync.web.dto.ProofView;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProofService {
    private static final Logger log = LoggerFactory.getLogger(ProofService.class);

    private final ProofRepository proofs;
    private final ProofAnchorService anchor;
    private final NearProperties near;
    private final ObjectMapper json;

    public ProofService(ProofRepository proofs, ProofAnchorService anchor, NearProperties near, ObjectMapper json) {
        this.proofs = proofs;
        this.anchor = anchor;
        this.near = near;
        this.json = json;
    }

    /** Store the SHA-256 of the canonical batch payload. Call inside the batch transaction, before saving items. */
    public Proof record(String kind, UUID batchId, String agentId, Instant receivedAt, List<?> acceptedItems) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("v", 1);
        payload.put("app", "fieldsync");
        payload.put("kind", kind);
        payload.put("batchId", batchId);
        payload.put("agentId", agentId);
        payload.put("receivedAt", receivedAt);
        payload.put("items", acceptedItems);
        String canonical = CanonicalJson.write(payload);

        Proof p = new Proof();
        p.hash = CanonicalJson.sha256Hex(canonical);
        p.kind = kind;
        p.batchId = batchId;
        p.agentId = agentId;
        p.itemCount = acceptedItems.size();
        p.payload = canonical;
        p.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        return proofs.save(p);
    }

    /** Anchor the batch's proof (outside the DB transaction, so a ledger outage never loses field data) and build the response. */
    public BatchResponse respond(BatchOutcome o) {
        ProofSummary summary = null;
        if (o.proofHash() != null) {
            Proof p = anchor(o.proofHash());
            summary = new ProofSummary(p.hash, p.txHash != null, p.network, p.txHash,
                    p.txHash == null ? null : near.explorerTxUrl(p.txHash), "/api/v1/proofs/" + p.hash);
        }
        Map<ItemStatus, Long> counts = new java.util.EnumMap<>(ItemStatus.class);
        for (ItemResult r : o.results()) counts.merge(r.status(), 1L, Long::sum);
        return new BatchResponse(o.batchId(), o.kind(), o.results().size(),
                counts.getOrDefault(ItemStatus.ACCEPTED, 0L).intValue(),
                counts.getOrDefault(ItemStatus.DUPLICATE, 0L).intValue(),
                counts.getOrDefault(ItemStatus.REJECTED, 0L).intValue(), summary, o.results());
    }

    @Transactional
    public Proof anchor(String hash) {
        Proof p = proofs.findById(hash).orElseThrow();
        if (p.txHash != null || !anchor.enabled()) {
            if (!anchor.enabled()) anchor.anchor(p.hash, p.kind); // logs that anchoring is off
            return p;
        }
        try {
            Optional<AnchorReceipt> r = anchor.anchor(p.hash, p.kind);
            if (r.isPresent()) {
                p.network = r.get().network();
                p.signer = r.get().signer();
                p.txHash = r.get().txHash();
                p.anchoredAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
            }
        } catch (RuntimeException e) {
            log.error("Proof {} stored but not anchored: {}", hash, e.getMessage());
        }
        return p;
    }

    /** Personal data in batch items; hidden from anyone but the agent who submitted the batch. */
    static final Set<String> PERSONAL_FIELDS = Set.of("fullName", "nrcNumber", "phone", "dateOfBirth", "address",
            "gpsLat", "gpsLng", "idPhotoRef", "borrowerName");
    static final String REDACTED = "[redacted]";

    /** {@code callerAgentId} sees the full payload only for its own batches; everyone else gets personal fields redacted. */
    @Transactional(readOnly = true)
    public Optional<ProofView> verify(String hash, String callerAgentId) {
        return proofs.findById(hash.toLowerCase()).map(p -> {
            boolean redact = !p.agentId.equals(callerAgentId);
            boolean integrity = CanonicalJson.sha256Hex(p.payload).equals(p.hash);
            Optional<String> onChain = p.txHash == null ? Optional.empty() : anchor.readBack(p.hash, p.signer);
            return new ProofView(p.hash, p.kind, p.batchId, p.agentId, p.itemCount, p.createdAt, integrity,
                    p.txHash != null, p.network, p.signer, p.txHash, p.txHash == null ? null : near.explorerTxUrl(p.txHash),
                    p.anchoredAt, onChain.orElse(null), p.txHash == null ? null : onChain.isPresent(), redact,
                    redact ? redact(parse(p.payload)) : parse(p.payload));
        });
    }

    @Transactional(readOnly = true)
    public List<ProofSummary> recent() {
        return proofs.findTop50ByOrderByCreatedAtDesc().stream()
                .map(p -> new ProofSummary(p.hash, p.txHash != null, p.network, p.txHash,
                        p.txHash == null ? null : near.explorerTxUrl(p.txHash), "/api/v1/proofs/" + p.hash))
                .toList();
    }

    private static JsonNode redact(JsonNode payload) {
        if (payload == null) return null;
        for (JsonNode item : payload.path("items")) {
            if (item instanceof ObjectNode o) {
                for (String f : PERSONAL_FIELDS) if (o.has(f) && !o.get(f).isNull()) o.put(f, REDACTED);
            }
        }
        return payload;
    }

    private JsonNode parse(String s) {
        try {
            return json.readTree(s);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
