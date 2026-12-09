package br.projetosd.web.dto;

// Estado de disponibilidade de um nó da blockchain (RF08)
public record NodeStatusDto(
        String nodeId,
        String role,
        boolean online,
        Integer blockCount,
        String message
) {
}
