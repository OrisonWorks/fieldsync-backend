package com.orisonworks.fieldsync.web.dto;

import java.util.List;
import java.util.UUID;

public record BatchResponse(UUID batchId, String kind, int received, int accepted, int duplicates, int rejected,
                            ProofSummary proof, List<ItemResult> results) {
}
