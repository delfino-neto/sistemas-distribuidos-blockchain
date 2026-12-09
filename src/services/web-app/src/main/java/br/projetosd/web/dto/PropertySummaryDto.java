package br.projetosd.web.dto;

// Visão consolidada de um imóvel com seu proprietário atual (RF02)
public record PropertySummaryDto(
        String imovelId,
        String endereco,
        String proprietarioAtual,
        String dataCadastro,
        String ultimaAtualizacao,
        int totalTransferencias
) {
}
