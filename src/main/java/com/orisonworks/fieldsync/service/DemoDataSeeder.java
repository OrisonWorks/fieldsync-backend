package com.orisonworks.fieldsync.service;

import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.repo.AgentRepository;
import com.orisonworks.fieldsync.repo.FieldOrderRepository;
import com.orisonworks.fieldsync.web.dto.CollectionDtos.CollectionItem;
import com.orisonworks.fieldsync.web.dto.CollectionDtos.CollectionMethod;
import com.orisonworks.fieldsync.web.dto.KycDtos.KycItem;
import com.orisonworks.fieldsync.web.dto.OrderDtos.LineItem;
import com.orisonworks.fieldsync.web.dto.OrderDtos.OrderItem;
import com.orisonworks.fieldsync.web.dto.OrderDtos.Payment;
import com.orisonworks.fieldsync.web.dto.OrderDtos.PaymentMethod;
import com.orisonworks.fieldsync.web.dto.OrderDtos.PaymentStatus;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Pushes sample batches through the real services on an empty database, so proofs and delta sync have data at once. */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final AgentRepository agents;
    private final FieldOrderRepository orderRepo;
    private final OrderService orders;
    private final KycService kyc;
    private final CollectionService collections;
    private final ProofService proofs;

    public DemoDataSeeder(AgentRepository agents, FieldOrderRepository orderRepo, OrderService orders, KycService kyc,
                          CollectionService collections, ProofService proofs) {
        this.agents = agents;
        this.orderRepo = orderRepo;
        this.orders = orders;
        this.kyc = kyc;
        this.collections = collections;
        this.proofs = proofs;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (orderRepo.count() > 0) return;
        Agent lusaka = agents.findById("AG-001").orElseThrow();
        Agent kitwe = agents.findById("AG-002").orElseThrow();
        Agent chipata = agents.findById("AG-003").orElseThrow();
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        proofs.respond(orders.submit(lusaka, List.of(
                order("order-1", lusaka, "DEV-LSK-01", "MR-001", now.minus(Duration.ofHours(30)),
                        List.of(line("MAZOE-2L", "Mazoe Orange 2L", 12, "68.50"), line("BREAD-700", "White bread 700g", 20, "27.00")),
                        new Payment(PaymentMethod.CASH, PaymentStatus.PAID, new BigDecimal("1362.00"), null)),
                order("order-2", lusaka, "DEV-LSK-01", "MR-002", now.minus(Duration.ofHours(29)),
                        List.of(line("MEALIE-25", "Breakfast mealie meal 25kg", 5, "285.00")),
                        new Payment(PaymentMethod.MOBILE_MONEY, PaymentStatus.PAID, new BigDecimal("1425.00"), "MTN-7Q3K9X21")),
                order("order-3", lusaka, "DEV-LSK-01", "MR-001", now.minus(Duration.ofHours(4)),
                        List.of(line("COOKOIL-2L", "Cooking oil 2L", 10, "112.00"), line("SUGAR-2", "White sugar 2kg", 10, "64.00")),
                        new Payment(PaymentMethod.CREDIT, PaymentStatus.PARTIAL, new BigDecimal("800.00"), null)))));

        proofs.respond(orders.submit(kitwe, List.of(
                order("order-4", kitwe, "DEV-KTW-07", "MR-003", now.minus(Duration.ofHours(8)),
                        List.of(line("CASTLE-375", "Castle lager 375ml (crate 12)", 6, "198.00")),
                        new Payment(PaymentMethod.BANK_TRANSFER, PaymentStatus.PAID, new BigDecimal("1188.00"), "ZANACO-55120")),
                order("order-5", kitwe, "DEV-KTW-07", "MR-004", now.minus(Duration.ofHours(2)),
                        List.of(line("SOAP-BOX", "Bathing soap (box of 24)", 2, "240.00")),
                        new Payment(PaymentMethod.CASH, PaymentStatus.UNPAID, BigDecimal.ZERO, null)))));

        proofs.respond(kyc.submit(chipata, List.of(
                new KycItem(id("kyc-1"), chipata.id, "DEV-CPT-03", now.minus(Duration.ofHours(26)), "Grace Tembo", "234567/61/1",
                        "+260977123456", LocalDate.of(1990, 3, 14), "Plot 12, Kapata, Chipata", -13.6406, 32.6464, "kyc/grace-tembo-nrc.jpg"),
                new KycItem(id("kyc-2"), chipata.id, "DEV-CPT-03", now.minus(Duration.ofHours(25)), "Joseph Zulu", "345678/62/1",
                        "+260966654321", LocalDate.of(1985, 11, 2), "Chiparamba, Chipata", -13.5600, 32.5500, "kyc/joseph-zulu-nrc.jpg"))));

        proofs.respond(collections.submit(chipata, List.of(
                new CollectionItem(id("collection-1"), chipata.id, "DEV-CPT-03", now.minus(Duration.ofHours(6)), "LN-2026-0041",
                        "Grace Tembo", new BigDecimal("450.00"), "ZMW", CollectionMethod.CASH, null),
                new CollectionItem(id("collection-2"), chipata.id, "DEV-CPT-03", now.minus(Duration.ofHours(5)), "LN-2026-0057",
                        "Joseph Zulu", new BigDecimal("300.00"), "ZMW", CollectionMethod.MOBILE_MONEY, "AIRTEL-PP81Z0"))));

        log.info("Seeded demo orders, KYC records and collections");
    }

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("fieldsync-demo:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private static OrderItem order(String name, Agent a, String device, String merchant, Instant at, List<LineItem> lines, Payment p) {
        return new OrderItem(id(name), a.id, device, merchant, at, "ZMW", lines, p);
    }

    private static LineItem line(String sku, String desc, int qty, String price) {
        return new LineItem(sku, desc, qty, new BigDecimal(price));
    }
}
