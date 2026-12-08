package com.orisonworks.fieldsync.service;

import com.orisonworks.fieldsync.web.dto.ItemResult;
import java.util.List;
import java.util.UUID;

/** Result of persisting a batch; {@code proofHash} is null when nothing was accepted. */
public record BatchOutcome(UUID batchId, String kind, List<ItemResult> results, String proofHash) {
}
