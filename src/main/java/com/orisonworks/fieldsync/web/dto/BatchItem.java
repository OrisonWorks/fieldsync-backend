package com.orisonworks.fieldsync.web.dto;

import java.time.Instant;
import java.util.UUID;

/** Common shape of every offline-captured record: a client-generated idempotency key, who captured it, and when. */
public interface BatchItem {
    UUID clientId();

    String agentId();

    Instant capturedTime();
}
