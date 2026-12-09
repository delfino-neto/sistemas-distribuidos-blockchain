package br.projetosd.common.model;

// Dados de domínio armazenados em cada bloco
public record BlockData(
        String operacao,
        String imovelId,
        String endereco,
        String proprietario
) {
}
