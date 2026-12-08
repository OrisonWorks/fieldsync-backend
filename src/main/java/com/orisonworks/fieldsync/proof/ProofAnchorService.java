package com.orisonworks.fieldsync.proof;

import java.util.Optional;

/** Writes a proof hash to an external ledger so third parties can verify it without trusting this database. */
public interface ProofAnchorService {

    /** True when credentials are configured and {@link #anchor} will actually write. */
    boolean enabled();

    String network();

    /** Anchor {@code hash}; returns empty when anchoring is disabled. Throws if the ledger write fails. */
    Optional<AnchorReceipt> anchor(String hash, String kind);

    /** Read back what the ledger holds for {@code hash} under {@code signer} (independent check). */
    Optional<String> readBack(String hash, String signer);
}
