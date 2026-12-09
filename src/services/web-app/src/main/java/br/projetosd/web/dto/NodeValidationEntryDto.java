package br.projetosd.web.dto;

import br.projetosd.common.dto.ValidationResult;

import java.util.List;

// Resultado de integridade de um nó individual no painel de validação (RF06)
public record NodeValidationEntryDto(
        String nodeId,
        String role,
        boolean online,
        boolean valid,
        int totalBlocks,
        List<String> errors
) {
    public static NodeValidationEntryDto fromValidation(String role, ValidationResult result) {
        return new NodeValidationEntryDto(
                result.nodeId(),
                role,
                true,
                result.valid(),
                result.totalBlocks(),
                result.errors()
        );
    }

    public static NodeValidationEntryDto offline(String nodeId, String role) {
        return new NodeValidationEntryDto(nodeId, role, false, false, 0, List.of("Nó indisponível."));
    }
}
