package com.orisonworks.fieldsync.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** SHA-256 of the canonical JSON of an accepted batch, optionally anchored on NEAR Social. */
@Entity
@Table(name = "proofs")
public class Proof {
    @Id
    public String hash;
    public String kind;
    public UUID batchId;
    public String agentId;
    public int itemCount;
    @Column(columnDefinition = "TEXT")
    public String payload;
    public Instant createdAt;
    public String network;
    public String signer;
    public String txHash;
    public Instant anchoredAt;
}
