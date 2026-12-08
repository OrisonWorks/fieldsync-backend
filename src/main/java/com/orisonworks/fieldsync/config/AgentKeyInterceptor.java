package com.orisonworks.fieldsync.config;

import com.orisonworks.fieldsync.domain.Agent;
import com.orisonworks.fieldsync.repo.AgentRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Demo-grade auth: every /api/** call needs a valid {@code X-Agent-Key}; the resolved agent is put on the request. */
@Component
public class AgentKeyInterceptor implements HandlerInterceptor {
    public static final String HEADER = "X-Agent-Key";
    public static final String AGENT_ATTR = "agent";

    private final AgentRepository agents;

    public AgentKeyInterceptor(AgentRepository agents) {
        this.agents = agents;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        if (HttpMethod.OPTIONS.matches(req.getMethod())) return true;
        String key = req.getHeader(HEADER);
        Optional<Agent> agent = key == null || key.isBlank() ? Optional.empty() : agents.findByApiKeyAndActiveTrue(key.trim());
        if (agent.isEmpty()) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
            res.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Missing or invalid " + HEADER + " header\"}");
            return false;
        }
        req.setAttribute(AGENT_ATTR, agent.get());
        return true;
    }
}
