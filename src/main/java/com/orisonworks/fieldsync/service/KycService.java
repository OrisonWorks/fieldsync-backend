package com.orisonworks.fieldsync.service;

import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.domain.KycRecord;
import com.orisonworks.fieldsync.domain.KycStatus;
import com.orisonworks.fieldsync.domain.Proof;
import com.orisonworks.fieldsync.repo.KycRecordRepository;
import com.orisonworks.fieldsync.web.dto.KycDtos.KycItem;
import com.orisonworks.fieldsync.web.dto.KycDtos.KycView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KycService {
    public static final String KIND = "kyc-batch";

    private final KycRecordRepository records;
    private final BatchTriage triage;
    private final ProofService proofs;

    public KycService(KycRecordRepository records, BatchTriage triage, ProofService proofs) {
        this.records = records;
        this.triage = triage;
        this.proofs = proofs;
    }

    @Transactional(readOnly = true)
    public List<KycView> list(Agent agent) {
        return records.findTop200ByAgentIdOrderByReceivedAtDesc(agent.id).stream()
                .map(k -> new KycView(k.clientRecordId, k.fullName, k.status, k.capturedAt, k.receivedAt, k.proofHash))
                .toList();
    }

    @Transactional
    public BatchOutcome submit(Agent agent, List<KycItem> items) {
        Set<UUID> existing = records.findAllById(BatchTriage.ids(items)).stream().map(k -> k.clientRecordId).collect(Collectors.toSet());
        BatchTriage.Result<KycItem> r = triage.triage(items, agent, existing,
                i -> i.dateOfBirth().isAfter(LocalDate.now().minusYears(18)) ? List.of("dateOfBirth: customer must be 18 or older") : List.of());

        UUID batchId = UUID.randomUUID();
        if (r.accepted().isEmpty()) return new BatchOutcome(batchId, KIND, r.results(), null);

        Instant receivedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        List<KycItem> accepted = r.accepted().stream().sorted(Comparator.comparing(KycItem::clientRecordId)).toList();
        Proof proof = proofs.record(KIND, batchId, agent.id, receivedAt, accepted);
        records.saveAll(accepted.stream().map(i -> {
            KycRecord k = new KycRecord();
            k.clientRecordId = i.clientRecordId();
            k.agentId = i.agentId();
            k.deviceId = i.deviceId();
            k.capturedAt = i.capturedAt();
            k.receivedAt = receivedAt;
            k.fullName = i.fullName();
            k.nrcNumber = i.nrcNumber();
            k.phone = i.phone();
            k.dateOfBirth = i.dateOfBirth();
            k.address = i.address();
            k.gpsLat = i.gpsLat();
            k.gpsLng = i.gpsLng();
            k.idPhotoRef = i.idPhotoRef();
            k.status = KycStatus.PENDING_REVIEW;
            k.proofHash = proof.hash;
            return k;
        }).toList());
        return new BatchOutcome(batchId, KIND, r.results(), proof.hash);
    }
}
