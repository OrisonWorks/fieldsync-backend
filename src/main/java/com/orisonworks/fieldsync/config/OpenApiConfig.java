package com.orisonworks.fieldsync.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    /** Document the shared error responses on every operation so Swagger doesn't label them "Undocumented". */
    @Bean
    OpenApiCustomizer errorResponses() {
        return api -> api.getPaths().forEach((path, item) -> item.readOperations().forEach(op -> {
            ApiResponses r = op.getResponses();
            r.putIfAbsent("400", new ApiResponse().description("Malformed JSON or invalid parameters"));
            if (path.startsWith("/api/v1/proofs")) {
                // Key optional: Authorize still sends it, so the submitting agent sees the unredacted payload.
                op.setSecurity(List.of(new SecurityRequirement(), new SecurityRequirement().addList("agentKey")));
            } else {
                r.putIfAbsent("401", new ApiResponse().description("Missing or invalid X-Agent-Key header"));
            }
        }));
    }

    @Bean
    OpenAPI fieldSyncOpenApi() {
        return new OpenAPI()
                .info(new Info().title("FieldSync demo API").version("v1").description("""
                        Offline-first sync for field agents: FMCG orders, KYC capture and loan collections.
                        Every accepted batch gets a SHA-256 proof, optionally anchored on NEAR.

                        Click **Authorize** and use a demo key: `demo-key-ag-001`, `demo-key-ag-002` or `demo-key-ag-003`.
                        Swagger shows "Authorized" for any text; call `GET /api/v1/agents/me` to check the key works.
                        The example request bodies are for AG-001 (`demo-key-ag-001`); running one twice returns DUPLICATE.

                        Proof verification is public; personal data in KYC and collection proofs is redacted unless the
                        key belongs to the agent who submitted the batch."""))
                .components(new Components().addSecuritySchemes("agentKey", new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(AgentKeyInterceptor.HEADER)))
                .addSecurityItem(new SecurityRequirement().addList("agentKey"));
    }
}
