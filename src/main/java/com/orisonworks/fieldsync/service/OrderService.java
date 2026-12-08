package com.orisonworks.fieldsync.service;

import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.domain.FieldOrder;
import com.orisonworks.fieldsync.domain.Merchant;
import com.orisonworks.fieldsync.domain.OrderLine;
import com.orisonworks.fieldsync.domain.Proof;
import com.orisonworks.fieldsync.repo.FieldOrderRepository;
import com.orisonworks.fieldsync.repo.MerchantRepository;
import com.orisonworks.fieldsync.web.dto.OrderDtos.DeltaSyncResponse;
import com.orisonworks.fieldsync.web.dto.OrderDtos.LineItem;
import com.orisonworks.fieldsync.web.dto.OrderDtos.OrderItem;
import com.orisonworks.fieldsync.web.dto.OrderDtos.OrderView;
import com.orisonworks.fieldsync.web.dto.OrderDtos.Payment;
import com.orisonworks.fieldsync.web.dto.OrderDtos.PaymentMethod;
import com.orisonworks.fieldsync.web.dto.OrderDtos.PaymentStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    public static final String KIND = "order-batch";
    static final int DELTA_PAGE = 500;

    private final FieldOrderRepository orders;
    private final MerchantRepository merchants;
    private final BatchTriage triage;
    private final ProofService proofs;

    public OrderService(FieldOrderRepository orders, MerchantRepository merchants, BatchTriage triage, ProofService proofs) {
        this.orders = orders;
        this.merchants = merchants;
        this.triage = triage;
        this.proofs = proofs;
    }

    @Transactional
    public BatchOutcome submit(Agent agent, List<OrderItem> items) {
        Set<UUID> existing = orders.findAllById(BatchTriage.ids(items)).stream().map(o -> o.clientOrderId).collect(Collectors.toSet());
        Set<String> merchantIds = merchants.findAll().stream().map(m -> m.id).collect(Collectors.toCollection(HashSet::new));
        BatchTriage.Result<OrderItem> r = triage.triage(items, agent, existing, i -> rules(i, merchantIds));

        UUID batchId = UUID.randomUUID();
        if (r.accepted().isEmpty()) return new BatchOutcome(batchId, KIND, r.results(), null);

        Instant receivedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        List<OrderItem> accepted = r.accepted().stream().sorted(Comparator.comparing(OrderItem::clientOrderId)).toList();
        Proof proof = proofs.record(KIND, batchId, agent.id, receivedAt, accepted);
        orders.saveAll(accepted.stream().map(i -> toEntity(i, receivedAt, proof.hash)).toList());
        return new BatchOutcome(batchId, KIND, r.results(), proof.hash);
    }

    @Transactional(readOnly = true)
    public DeltaSyncResponse delta(String agentId, Instant since) {
        Instant serverTime = Instant.now();
        Instant from = since == null ? Instant.EPOCH : since;
        List<FieldOrder> page = orders.findByAgentIdAndReceivedAtAfterOrderByReceivedAtAsc(agentId, from, PageRequest.of(0, DELTA_PAGE + 1));
        boolean hasMore = page.size() > DELTA_PAGE;
        if (hasMore) page = page.subList(0, DELTA_PAGE);
        // Cursor is the server's receivedAt, so device clock drift cannot hide records.
        Instant next = hasMore ? page.get(page.size() - 1).receivedAt : (page.isEmpty() ? from : page.get(page.size() - 1).receivedAt);
        List<OrderView> views = page.stream().map(OrderService::toView).toList();
        return new DeltaSyncResponse(agentId, since, serverTime, next, hasMore, views.size(), views);
    }

    @Transactional(readOnly = true)
    public List<Merchant> merchants() {
        return merchants.findAll();
    }

    static BigDecimal total(List<LineItem> lines) {
        return lines.stream().map(l -> l.unitPrice().multiply(BigDecimal.valueOf(l.quantity()))).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static List<String> rules(OrderItem i, Set<String> merchantIds) {
        List<String> errors = new ArrayList<>();
        if (!merchantIds.contains(i.merchantId())) errors.add("merchantId: unknown merchant " + i.merchantId());
        BigDecimal total = total(i.lineItems());
        Payment p = i.payment();
        if (p.amount().compareTo(total) > 0) errors.add("payment.amount: exceeds order total " + total);
        if (p.status() == PaymentStatus.PAID && p.amount().compareTo(total) != 0) errors.add("payment.amount: must equal order total " + total + " when PAID");
        if (p.status() == PaymentStatus.UNPAID && p.amount().signum() != 0) errors.add("payment.amount: must be 0 when UNPAID");
        if (p.method() == PaymentMethod.MOBILE_MONEY && p.status() != PaymentStatus.UNPAID && (p.reference() == null || p.reference().isBlank())) {
            errors.add("payment.reference: mobile-money transaction ID is required");
        }
        return errors;
    }

    private static FieldOrder toEntity(OrderItem i, Instant receivedAt, String proofHash) {
        FieldOrder o = new FieldOrder();
        o.clientOrderId = i.clientOrderId();
        o.agentId = i.agentId();
        o.deviceId = i.deviceId();
        o.merchantId = i.merchantId();
        o.capturedAt = i.capturedAt();
        o.receivedAt = receivedAt;
        o.currency = i.currency() == null ? "ZMW" : i.currency();
        o.totalAmount = total(i.lineItems());
        o.paymentMethod = i.payment().method().name();
        o.paymentStatus = i.payment().status().name();
        o.paymentAmount = i.payment().amount();
        o.paymentReference = i.payment().reference();
        o.proofHash = proofHash;
        int n = 1;
        for (LineItem l : i.lineItems()) {
            OrderLine line = new OrderLine();
            line.lineNo = n++;
            line.sku = l.sku();
            line.description = l.description();
            line.quantity = l.quantity();
            line.unitPrice = l.unitPrice();
            o.lines.add(line);
        }
        return o;
    }

    private static OrderView toView(FieldOrder o) {
        List<LineItem> lines = o.lines.stream().map(l -> new LineItem(l.sku, l.description, l.quantity, l.unitPrice)).toList();
        Payment p = new Payment(PaymentMethod.valueOf(o.paymentMethod), PaymentStatus.valueOf(o.paymentStatus), o.paymentAmount, o.paymentReference);
        return new OrderView(o.clientOrderId, o.agentId, o.deviceId, o.merchantId, o.capturedAt, o.receivedAt, o.currency,
                o.totalAmount, lines, p, o.proofHash);
    }
}
