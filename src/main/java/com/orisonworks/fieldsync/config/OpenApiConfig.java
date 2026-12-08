package com.orisonworks.fieldsync.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI fieldSyncOpenApi() {
        return new OpenAPI()
                .info(new Info().title("FieldSync demo API").version("v1").description("""
                        Offline-first sync for field agents: FMCG orders, KYC capture and loan collections.
                        Every accepted batch gets a SHA-256 proof, optionally anchored on NEAR.

                        Click **Authorize** and use a demo key: `demo-key-ag-001`, `demo-key-ag-002` or `demo-key-ag-003`.
                        Proof verification is public."""))
                .components(new Components().addSecuritySchemes("agentKey", new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(AgentKeyInterceptor.HEADER)))
                .addSecurityItem(new SecurityRequirement().addList("agentKey"));
    }
}
