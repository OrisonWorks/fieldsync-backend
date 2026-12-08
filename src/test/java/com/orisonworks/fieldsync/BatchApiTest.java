package com.orisonworks.fieldsync;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class BatchApiTest {
    private static final String KEY = "demo-key-ag-001";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;

    private String order(UUID id, String merchant, String paymentStatus, String amount) {
        return """
                {"clientOrderId":"%s","agentId":"AG-001","deviceId":"DEV-T","merchantId":"%s","capturedAt":"%s",
                 "lineItems":[{"sku":"S1","description":"Soap","quantity":2,"unitPrice":10.50}],
                 "payment":{"method":"CASH","status":"%s","amount":%s}}
                """.formatted(id, merchant, Instant.now().minusSeconds(60), paymentStatus, amount);
    }

    private JsonNode postJson(String path, String body) throws Exception {
        String res = mvc.perform(post(path).header("X-Agent-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return json.readTree(res);
    }

    @Test
    void rejectsMissingKey() throws Exception {
        mvc.perform(get("/api/v1/orders")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/orders").header("X-Agent-Key", "nope")).andExpect(status().isUnauthorized());
    }

    @Test
    void orderBatchIsIdempotentWithPerItemResultsAndProof() throws Exception {
        UUID good = UUID.randomUUID();
        UUID badMerchant = UUID.randomUUID();
        UUID badAmount = UUID.randomUUID();
        String batch = "{\"items\":[" + order(good, "MR-001", "PAID", "21.00") + "," + order(badMerchant, "MR-999", "PAID", "21.00") + ","
                + order(badAmount, "MR-001", "PAID", "5.00") + "," + order(good, "MR-001", "PAID", "21.00") + "]}";

        JsonNode r = postJson("/api/v1/orders/batch", batch);
        assert r.get("accepted").asInt() == 1 : r;
        assert r.get("rejected").asInt() == 2 : r;
        assert r.get("duplicates").asInt() == 1 : r;
        assert r.at("/results/1/errors/0").asText().startsWith("merchantId") : r;
        String hash = r.at("/proof/hash").asText();
        assert hash.length() == 64 : r;

        JsonNode again = postJson("/api/v1/orders/batch", "{\"items\":[" + order(good, "MR-001", "PAID", "21.00") + "]}");
        assert again.at("/results/0/status").asText().equals("DUPLICATE") : again;
        assert again.get("proof").isNull() : again;

        mvc.perform(get("/api/v1/proofs/" + hash))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.integrityOk").value(true))
                .andExpect(jsonPath("$.anchored").value(false))
                .andExpect(jsonPath("$.itemCount").value(1))
                .andExpect(jsonPath("$.payload.items[0].clientOrderId").value(good.toString()));
        mvc.perform(get("/api/v1/proofs/" + "0".repeat(64))).andExpect(status().isNotFound());
    }

    @Test
    void rejectsItemsForAnotherAgent() throws Exception {
        String other = order(UUID.randomUUID(), "MR-001", "PAID", "21.00").replace("AG-001", "AG-002");
        JsonNode r = postJson("/api/v1/orders/batch", "{\"items\":[" + other + "]}");
        assert r.at("/results/0/status").asText().equals("REJECTED") : r;
        assert r.get("proof").isNull() : r;
    }

    @Test
    void deltaSyncReturnsOnlyNewerOrders() throws Exception {
        JsonNode first = json.readTree(mvc.perform(get("/api/v1/orders").header("X-Agent-Key", KEY))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String cursor = first.get("nextSince").asText();

        UUID id = UUID.randomUUID();
        postJson("/api/v1/orders/batch", "{\"items\":[" + order(id, "MR-002", "UNPAID", "0") + "]}");

        mvc.perform(get("/api/v1/orders").param("since", cursor).header("X-Agent-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders", hasSize(1)))
                .andExpect(jsonPath("$.orders[0].clientOrderId").value(id.toString()))
                .andExpect(jsonPath("$.orders[0].totalAmount").value(21.0));
        mvc.perform(get("/api/v1/orders").param("agentId", "AG-002").header("X-Agent-Key", KEY)).andExpect(status().isForbidden());
    }

    @Test
    void kycAndCollectionsBatches() throws Exception {
        UUID k = UUID.randomUUID();
        String kyc = """
                {"items":[
                 {"clientRecordId":"%s","agentId":"AG-001","deviceId":"D","capturedAt":"2026-01-05T10:00:00Z","fullName":"Test Person",
                  "nrcNumber":"111111/11/1","phone":"+260971111111","dateOfBirth":"1990-01-01"},
                 {"clientRecordId":"%s","agentId":"AG-001","deviceId":"D","capturedAt":"2026-01-05T10:00:00Z","fullName":"Bad NRC",
                  "nrcNumber":"12345","phone":"+260971111111","dateOfBirth":"1990-01-01"}]}
                """.formatted(k, UUID.randomUUID());
        mvc.perform(post("/api/v1/kyc/batch").header("X-Agent-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(kyc))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(1))
                .andExpect(jsonPath("$.results[1].status").value("REJECTED"))
                .andExpect(jsonPath("$.proof.hash", notNullValue()));

        String collections = """
                {"items":[{"clientRecordId":"%s","agentId":"AG-001","deviceId":"D","collectedAt":"2026-01-05T10:00:00Z",
                  "loanAccountId":"LN-1","borrowerName":"Test Person","amount":100,"method":"MOBILE_MONEY"}]}
                """.formatted(UUID.randomUUID());
        mvc.perform(post("/api/v1/collections/batch").header("X-Agent-Key", KEY).contentType(MediaType.APPLICATION_JSON).content(collections))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results[0].errors[0]").value("receiptNo: required for MOBILE_MONEY repayments"))
                .andExpect(jsonPath("$.proof", nullValue()));
    }

    @Test
    void publicKycProofIsRedactedUnlessOwnerKey() throws Exception {
        UUID k = UUID.randomUUID();
        String kyc = """
                {"items":[{"clientRecordId":"%s","agentId":"AG-001","deviceId":"D","capturedAt":"2026-01-05T10:00:00Z",
                  "fullName":"Secret Person","nrcNumber":"222222/22/1","phone":"+260972222222","dateOfBirth":"1991-02-02"}]}
                """.formatted(k);
        String hash = postJson("/api/v1/kyc/batch", kyc).at("/proof/hash").asText();

        for (String key : new String[] {null, "demo-key-ag-002", "bogus"}) {
            var req = get("/api/v1/proofs/" + hash);
            if (key != null) req = req.header("X-Agent-Key", key);
            String body = mvc.perform(req).andExpect(status().isOk())
                    .andExpect(jsonPath("$.payloadRedacted").value(true))
                    .andExpect(jsonPath("$.integrityOk").value(true))
                    .andExpect(jsonPath("$.payload.items[0].fullName").value("[redacted]"))
                    .andExpect(jsonPath("$.payload.items[0].clientRecordId").value(k.toString()))
                    .andReturn().getResponse().getContentAsString();
            assert !body.contains("222222/22/1") && !body.contains("+260972222222") && !body.contains("1991-02-02") : body;
        }
        mvc.perform(get("/api/v1/proofs/" + hash).header("X-Agent-Key", KEY))
                .andExpect(jsonPath("$.payloadRedacted").value(false))
                .andExpect(jsonPath("$.payload.items[0].nrcNumber").value("222222/22/1"));

        mvc.perform(get("/api/v1/kyc").header("X-Agent-Key", KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.clientRecordId == '" + k + "')].status").value("PENDING_REVIEW"));
    }

    @Test
    void swaggerExamplesAreAccepted() throws Exception {
        JsonNode docs = json.readTree(mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString());
        for (String path : new String[] {"/api/v1/orders/batch", "/api/v1/kyc/batch", "/api/v1/collections/batch"}) {
            JsonNode examples = docs.at("/paths/" + path.replace("/", "~1") + "/post/requestBody/content/application~1json/examples");
            String example = examples.elements().next().get("value").toString();
            JsonNode r = postJson(path, example);
            assert r.get("rejected").asInt() == 0 : path + " " + r;
            assert docs.at("/paths/" + path.replace("/", "~1") + "/post/responses/401").isObject() : path;
        }
    }

    @Test
    void seededDemoDataIsVisible() throws Exception {
        mvc.perform(get("/api/v1/proofs")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(4)));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
