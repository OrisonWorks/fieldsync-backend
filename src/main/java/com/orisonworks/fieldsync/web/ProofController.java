package com.orisonworks.fieldsync.web;

import com.orisonworks.fieldsync.service.ProofService;
import com.orisonworks.fieldsync.web.dto.ProofSummary;
import com.orisonworks.fieldsync.web.dto.ProofView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/proofs")
@Tag(name = "Proofs (public)")
@SecurityRequirements
public class ProofController {
    private final ProofService proofs;

    public ProofController(ProofService proofs) {
        this.proofs = proofs;
    }

    @GetMapping("/{hash}")
    @Operation(summary = "Verify a batch proof",
            description = "Re-hashes the stored canonical payload and, if anchored, reads the hash back from NEAR Social.")
    public ProofView verify(@PathVariable String hash) {
        return proofs.verify(hash).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No proof with hash " + hash));
    }

    @GetMapping
    @Operation(summary = "Latest 50 proofs")
    public List<ProofSummary> recent() {
        return proofs.recent();
    }
}
