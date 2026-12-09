package br.projetosd.web.dto;

// Entrada individual no histórico de propriedade de um imóvel (RF04)
public record OwnershipHistoryItemDto(
        int blockIndex,
        String timestamp,
        String operacao,
        String proprietario,
        String endereco,
        String blockHash
) {
}
