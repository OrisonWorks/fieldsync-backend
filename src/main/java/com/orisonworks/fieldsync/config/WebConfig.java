package com.orisonworks.fieldsync.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final AgentKeyInterceptor agentKey;

    public WebConfig(AgentKeyInterceptor agentKey) {
        this.agentKey = agentKey;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(agentKey).addPathPatterns("/api/**").excludePathPatterns("/api/v1/proofs", "/api/v1/proofs/**");
    }

    /** The Auto AI client runs in a browser / webview, so allow cross-origin calls in this demo. */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOrigins("*").allowedMethods("GET", "POST", "OPTIONS").allowedHeaders("*");
    }
}
