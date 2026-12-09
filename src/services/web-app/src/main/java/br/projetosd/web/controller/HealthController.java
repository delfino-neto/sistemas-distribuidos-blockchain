package br.projetosd.web.controller;

import br.projetosd.common.dto.HealthResponse;
import br.projetosd.web.config.WebProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final WebProperties webProperties;

    public HealthController(WebProperties webProperties) {
        this.webProperties = webProperties;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return HealthResponse.up(webProperties.getServerId(), "WEB");
    }

    @GetMapping("/server-info")
    public Map<String, Object> serverInfo() {
        return Map.of(
                "serverId", webProperties.getServerId(),
                "message", "Requisição atendida pelo servidor " + webProperties.getServerId(),
                "timestamp", Instant.now().toString()
        );
    }
}
