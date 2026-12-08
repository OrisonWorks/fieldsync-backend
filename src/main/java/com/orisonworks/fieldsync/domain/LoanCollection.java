package com.orisonworks.fieldsync.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "collections")
public class LoanCollection {
    @Id
    public UUID clientRecordId;
    public String agentId;
    public String deviceId;
    public Instant collectedAt;
    public Instant receivedAt;
    public String loanAccountId;
    public String borrowerName;
    public BigDecimal amount;
    public String currency;
    public String method;
    public String receiptNo;
    public String proofHash;
}
