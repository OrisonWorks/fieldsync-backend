package com.orisonworks.fieldsync.proof;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NearTransactionTest {

    @Test
    void base58RoundTrip() {
        byte[] raw = HexFormat.of().parseHex("00000102ff10");
        assertArrayEquals(raw, Base58.decode(Base58.encode(raw)));
        assertEquals("11", Base58.encode(new byte[2]));
    }

    @Test
    void canonicalJsonSortsKeys() {
        String a = CanonicalJson.write(Map.of("b", 1, "a", Map.of("z", 1, "y", 2)));
        assertEquals("{\"a\":{\"y\":2,\"z\":1},\"b\":1}", a);
        assertEquals(64, CanonicalJson.sha256Hex(a).length());
    }

    /** Expected bytes produced by near-api-js `createTransaction(...)` + `encodeTransaction` for the same inputs. */
    @Test
    void borshMatchesNearApiJs() {
        byte[] pk = new byte[32];
        for (int i = 0; i < 32; i++) pk[i] = (byte) i;
        byte[] block = new byte[32];
        for (int i = 0; i < 32; i++) block[i] = (byte) (255 - i);
        byte[] tx = NearProofAnchorService.serializeFunctionCallTx("alice.testnet", pk, 7, "v1.social08.testnet", block, "set",
                "{\"a\":1}".getBytes(StandardCharsets.UTF_8), 100_000_000_000_000L, new BigInteger("10000000000000000000000"));
        assertEquals(EXPECTED, HexFormat.of().formatHex(tx));
    }

    private static final String EXPECTED = "0d000000616c6963652e746573746e657400000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f"
            + "07000000000000001300000076312e736f6369616c30382e746573746e6574fffefdfcfbfaf9f8f7f6f5f4f3f2f1f0efeeedecebeae9e8e7e6e5e4e3e2e1e0"
            + "010000000203000000736574070000007b2261223a317d00407a10f35a0000000040b2bac9e0191e02000000000000";
}
