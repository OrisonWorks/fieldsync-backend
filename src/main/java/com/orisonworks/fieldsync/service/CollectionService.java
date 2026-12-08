package com.orisonworks.fieldsync.service;

import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.domain.LoanCollection;
import com.orisonworks.fieldsync.domain.Proof;
import com.orisonworks.fieldsync.repo.LoanCollectionRepository;
import com.orisonworks.fieldsync.web.dto.CollectionDtos.CollectionItem;
import com.orisonworks.fieldsync.web.dto.CollectionDtos.CollectionMethod;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CollectionService {
    public static final String KIND = "collection-batch";

    private final LoanCollectionRepository collections;
    private final BatchTriage triage;
    private final ProofService proofs;

    public CollectionService(LoanCollectionRepository collections, BatchTriage triage, ProofService proofs) {
        this.collections = collections;
        this.triage = triage;
        this.proofs = proofs;
    }

    @Transactional
    public BatchOutcome submit(Agent agent, List<CollectionItem> items) {
        Set<UUID> existing = collections.findAllById(BatchTriage.ids(items)).stream().map(c -> c.clientRecordId).collect(Collectors.toSet());
        BatchTriage.Result<CollectionItem> r = triage.triage(items, agent, existing,
                i -> i.method() != CollectionMethod.CASH && (i.receiptNo() == null || i.receiptNo().isBlank())
                        ? List.of("receiptNo: required for " + i.method() + " repayments") : List.of());

        UUID batchId = UUID.randomUUID();
        if (r.accepted().isEmpty()) return new BatchOutcome(batchId, KIND, r.results(), null);

        Instant receivedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        List<CollectionItem> accepted = r.accepted().stream().sorted(Comparator.comparing(CollectionItem::clientRecordId)).toList();
        Proof proof = proofs.record(KIND, batchId, agent.id, receivedAt, accepted);
        collections.saveAll(accepted.stream().map(i -> {
            LoanCollection c = new LoanCollection();
            c.clientRecordId = i.clientRecordId();
            c.agentId = i.agentId();
            c.deviceId = i.deviceId();
            c.collectedAt = i.collectedAt();
            c.receivedAt = receivedAt;
            c.loanAccountId = i.loanAccountId();
            c.borrowerName = i.borrowerName();
            c.amount = i.amount();
            c.currency = i.currency() == null ? "ZMW" : i.currency();
            c.method = i.method().name();
            c.receiptNo = i.receiptNo();
            c.proofHash = proof.hash;
            return c;
        }).toList());
        return new BatchOutcome(batchId, KIND, r.results(), proof.hash);
    }
}
