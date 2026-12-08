package com.orisonworks.fieldsync.web.dto;

import java.util.List;
import java.util.UUID;

public record ItemResult(UUID clientId, ItemStatus status, List<String> errors) {
}
