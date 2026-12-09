package br.projetosd.common.dto;

import java.time.Instant;

// Resposta padrão de health check dos serviços
public record HealthResponse(
        String serviceId,
        String role,
        String status,
        Instant timestamp
) {
    public static HealthResponse up(String serviceId, String role) {
        return new HealthResponse(serviceId, role, "UP", Instant.now());
    }
}
