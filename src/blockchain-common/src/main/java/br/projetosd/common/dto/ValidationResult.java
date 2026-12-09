package br.projetosd.common.dto;

import java.util.List;

// Resultado da verificação de integridade de uma cadeia
public record ValidationResult(
        String nodeId,
        boolean valid,
        int totalBlocks,
        List<String> errors
) {
}
