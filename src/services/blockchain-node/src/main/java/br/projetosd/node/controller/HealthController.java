package br.projetosd.node.controller;

import br.projetosd.common.dto.HealthResponse;
import br.projetosd.node.config.NodeProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    private final NodeProperties nodeProperties;

    public HealthController(NodeProperties nodeProperties) {
        this.nodeProperties = nodeProperties;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        return HealthResponse.up(nodeProperties.getId(), nodeProperties.getRole());
    }
}
