package br.projetosd.common.crypto;

import br.projetosd.common.dto.ValidationResult;
import br.projetosd.common.model.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// Valida integridade de hashes, encadeamento e sequência dos blocos
public final class BlockchainValidator {

    private BlockchainValidator() {
    }

    public static ValidationResult validate(String nodeId, List<Block> chain) {
        List<String> errors = new ArrayList<>();

        if (chain == null || chain.isEmpty()) {
            errors.add("Cadeia vazia: bloco gênese ausente.");
            return new ValidationResult(nodeId, false, 0, errors);
        }

        Block expectedGenesis = Block.genesis();
        Block first = chain.get(0);
        if (!Objects.equals(expectedGenesis, first)) {
            errors.add("Bloco 0: bloco gênese não corresponde ao esperado.");
        }

        for (int i = 0; i < chain.size(); i++) {
            Block current = chain.get(i);
            if (current == null) {
                errors.add("Bloco " + i + ": bloco nulo.");
                continue;
            }

            if (current.index() != i) {
                errors.add("Bloco " + i + ": índice fora de sequência (encontrado " + current.index() + ").");
            }

            if (current.data() == null) {
                errors.add("Bloco " + i + ": dados ausentes.");
            }

            String expectedHash = HashUtil.calculateHash(current);
            if (!Objects.equals(expectedHash, current.hash())) {
                errors.add("Bloco " + i + ": hash inválido (conteúdo alterado).");
            }

            if (i > 0) {
                Block previous = chain.get(i - 1);
                if (previous != null && !Objects.equals(previous.hash(), current.previousHash())) {
                    errors.add("Bloco " + i + ": previousHash não corresponde ao hash do bloco " + (i - 1) + ".");
                }
            }
        }

        return new ValidationResult(nodeId, errors.isEmpty(), chain.size(), errors);
    }

    // Valida se um novo bloco pode ser encadeado após o último bloco atual
    public static boolean isValidNextBlock(Block lastBlock, Block candidate) {
        if (lastBlock == null || candidate == null || candidate.data() == null) {
            return false;
        }
        if (candidate.index() != lastBlock.index() + 1) {
            return false;
        }
        if (!Objects.equals(lastBlock.hash(), candidate.previousHash())) {
            return false;
        }
        String expectedHash = HashUtil.calculateHash(candidate);
        return Objects.equals(expectedHash, candidate.hash());
    }
}
