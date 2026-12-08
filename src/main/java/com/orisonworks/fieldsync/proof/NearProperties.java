package com.orisonworks.fieldsync.proof;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("near")
public record NearProperties(String network, String accountId, String privateKey, String rpcUrl) {

    public boolean mainnet() {
        return "mainnet".equalsIgnoreCase(network);
    }

    public String networkName() {
        return mainnet() ? "mainnet" : "testnet";
    }

    public String rpc() {
        if (rpcUrl != null && !rpcUrl.isBlank()) return rpcUrl;
        return mainnet() ? "https://rpc.mainnet.fastnear.com" : "https://rpc.testnet.fastnear.com";
    }

    public String socialContract() {
        return mainnet() ? "social.near" : "v1.social08.testnet";
    }

    public String explorerTxUrl(String txHash) {
        return (mainnet() ? "https://nearblocks.io" : "https://testnet.nearblocks.io") + "/txns/" + txHash;
    }

    public boolean configured() {
        return accountId != null && !accountId.isBlank() && privateKey != null && !privateKey.isBlank();
    }
}
