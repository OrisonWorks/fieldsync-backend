package com.orisonworks.fieldsync.proof;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.EdECPrivateKeySpec;
import java.security.spec.NamedParameterSpec;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Anchors proof hashes on NEAR Social (SocialDB) under {@code <account>/proofs/<hash>}, mirroring Busongo's
 * {@code src/lib/web3/near.ts}. Without {@code NEAR_ACCOUNT_ID} and {@code NEAR_PRIVATE_KEY} it only logs.
 */
@Service
public class NearProofAnchorService implements ProofAnchorService {
    private static final Logger log = LoggerFactory.getLogger(NearProofAnchorService.class);
    private static final BigInteger DEPOSIT_YOCTO = new BigInteger("10000000000000000000000"); // 0.01 NEAR storage
    private static final long GAS = 100_000_000_000_000L; // 100 Tgas
    private static final byte ACTION_FUNCTION_CALL = 2;
    private static final byte KEY_TYPE_ED25519 = 0;

    private final NearProperties props;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public NearProofAnchorService(NearProperties props, ObjectMapper json) {
        this.props = props;
        this.json = json;
    }

    @Override
    public boolean enabled() {
        return props.configured();
    }

    @Override
    public String network() {
        return props.networkName();
    }

    @Override
    public Optional<AnchorReceipt> anchor(String hash, String kind) {
        if (!enabled()) {
            log.info("NEAR anchoring disabled (set NEAR_ACCOUNT_ID and NEAR_PRIVATE_KEY); proof {} ({}) stored off-chain only", hash, kind);
            return Optional.empty();
        }
        try {
            String signer = props.accountId();
            byte[] keyBytes = Base58.decode(props.privateKey().replaceFirst("^ed25519:", ""));
            if (keyBytes.length != 64) throw new IllegalStateException("NEAR_PRIVATE_KEY must be an ed25519 secret key (64 bytes)");
            byte[] seed = Arrays.copyOfRange(keyBytes, 0, 32);
            byte[] publicKey = Arrays.copyOfRange(keyBytes, 32, 64);

            JsonNode key = rpc("query", Map.of("request_type", "view_access_key", "finality", "final",
                    "account_id", signer, "public_key", "ed25519:" + Base58.encode(publicKey)));
            long nonce = key.path("nonce").asLong() + 1;
            byte[] blockHash = Base58.decode(key.path("block_hash").asText());

            byte[] args = json.writeValueAsBytes(Map.of("data", Map.of(signer, Map.of("proofs", Map.of(hash, kind)))));
            byte[] tx = serializeFunctionCallTx(signer, publicKey, nonce, props.socialContract(), blockHash, "set", args, GAS, DEPOSIT_YOCTO);
            byte[] signature = sign(seed, MessageDigest.getInstance("SHA-256").digest(tx));

            ByteArrayOutputStream signed = new ByteArrayOutputStream();
            signed.writeBytes(tx);
            signed.write(KEY_TYPE_ED25519);
            signed.writeBytes(signature);

            JsonNode result = rpc("send_tx", Map.of("signed_tx_base64", Base64.getEncoder().encodeToString(signed.toByteArray()),
                    "wait_until", "EXECUTED_OPTIMISTIC"));
            if (result.path("status").has("Failure")) throw new IllegalStateException("NEAR tx failed: " + result.path("status"));
            String txHash = result.path("transaction").path("hash").asText();
            log.info("Anchored proof {} on NEAR {}: {}", hash, network(), props.explorerTxUrl(txHash));
            return Optional.of(new AnchorReceipt(network(), signer, txHash));
        } catch (IOException | InterruptedException | java.security.GeneralSecurityException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("NEAR anchoring failed: " + e.getMessage(), e);
        }
    }

    @Override
    public Optional<String> readBack(String hash, String signer) {
        if (signer == null || signer.isBlank()) return Optional.empty();
        try {
            byte[] args = json.writeValueAsBytes(Map.of("keys", List.of(signer + "/proofs/" + hash)));
            JsonNode r = rpc("query", Map.of("request_type", "call_function", "finality", "optimistic",
                    "account_id", props.socialContract(), "method_name", "get", "args_base64", Base64.getEncoder().encodeToString(args)));
            byte[] raw = new byte[r.path("result").size()];
            for (int i = 0; i < raw.length; i++) raw[i] = (byte) r.path("result").get(i).asInt();
            JsonNode v = json.readTree(raw).path(signer).path("proofs").path(hash);
            return v.isMissingNode() || v.isNull() ? Optional.empty() : Optional.of(v.asText());
        } catch (Exception e) {
            log.warn("NEAR read-back for {} failed: {}", hash, e.getMessage());
            return Optional.empty();
        }
    }

    public String explorerTxUrl(String txHash) {
        return props.explorerTxUrl(txHash);
    }

    private JsonNode rpc(String method, Object params) throws IOException, InterruptedException {
        byte[] body = json.writeValueAsBytes(Map.of("jsonrpc", "2.0", "id", "fieldsync", "method", method, "params", params));
        HttpRequest req = HttpRequest.newBuilder(URI.create(props.rpc())).timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        HttpResponse<byte[]> res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (res.statusCode() == 429 || res.statusCode() >= 500) {
            Thread.sleep(1000);
            res = http.send(req, HttpResponse.BodyHandlers.ofByteArray());
        }
        JsonNode j = json.readTree(res.body());
        if (j.has("error")) {
            JsonNode err = j.get("error");
            throw new IOException(err.path("cause").path("name").asText(err.path("message").asText("NEAR RPC error")));
        }
        return j.path("result");
    }

    private static byte[] sign(byte[] seed, byte[] message) throws java.security.GeneralSecurityException {
        PrivateKey pk = KeyFactory.getInstance("Ed25519").generatePrivate(new EdECPrivateKeySpec(NamedParameterSpec.ED25519, seed));
        Signature s = Signature.getInstance("Ed25519");
        s.initSign(pk);
        s.update(message);
        return s.sign();
    }

    /** Borsh-serialised NEAR {@code Transaction} with a single FunctionCall action. */
    static byte[] serializeFunctionCallTx(String signerId, byte[] publicKey, long nonce, String receiverId, byte[] blockHash,
                                          String methodName, byte[] args, long gas, BigInteger deposit) {
        Borsh b = new Borsh();
        b.string(signerId);
        b.u8(KEY_TYPE_ED25519).raw(publicKey);
        b.u64(nonce);
        b.string(receiverId);
        b.raw(blockHash);
        b.u32(1);
        b.u8(ACTION_FUNCTION_CALL);
        b.string(methodName);
        b.u32(args.length).raw(args);
        b.u64(gas);
        b.u128(deposit);
        return b.bytes();
    }

    private static final class Borsh {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        Borsh u8(int v) { out.write(v); return this; }
        Borsh u32(int v) { return raw(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()); }
        Borsh u64(long v) { return raw(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).array()); }
        Borsh raw(byte[] v) { out.writeBytes(v); return this; }

        Borsh string(String s) {
            byte[] v = s.getBytes(StandardCharsets.UTF_8);
            return u32(v.length).raw(v);
        }

        Borsh u128(BigInteger v) {
            byte[] be = v.toByteArray();
            byte[] le = new byte[16];
            for (int i = 0; i < be.length && i < 16; i++) le[i] = be[be.length - 1 - i];
            return raw(le);
        }

        byte[] bytes() { return out.toByteArray(); }
    }
}
