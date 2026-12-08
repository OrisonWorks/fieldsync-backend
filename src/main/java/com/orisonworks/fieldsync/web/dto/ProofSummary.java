package com.orisonworks.fieldsync.web.dto;

public record ProofSummary(String hash, boolean anchored, String network, String txHash, String explorerUrl, String verifyUrl) {
}
