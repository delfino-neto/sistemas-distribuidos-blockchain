package br.projetosd.web.dto;

// Payload para cadastro de imóvel (RF01)
public record RegisterPropertyRequest(
        String imovelId,
        String endereco,
        String proprietario
) {
}
