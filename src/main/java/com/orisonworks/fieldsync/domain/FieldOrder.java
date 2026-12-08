package com.orisonworks.fieldsync.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
public class FieldOrder {
    @Id
    public UUID clientOrderId;
    public String agentId;
    public String deviceId;
    public String merchantId;
    public Instant capturedAt;
    public Instant receivedAt;
    public String currency;
    public BigDecimal totalAmount;
    public String paymentMethod;
    public String paymentStatus;
    public BigDecimal paymentAmount;
    public String paymentReference;
    public String proofHash;

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @JoinColumn(name = "client_order_id", nullable = false)
    @OrderBy("lineNo")
    public List<OrderLine> lines = new ArrayList<>();
}
