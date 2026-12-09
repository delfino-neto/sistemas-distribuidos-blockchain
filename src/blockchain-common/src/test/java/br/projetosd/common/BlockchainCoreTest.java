package br.projetosd.common;

import br.projetosd.common.crypto.BlockchainValidator;
import br.projetosd.common.crypto.HashUtil;
import br.projetosd.common.dto.ValidationResult;
import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;
import br.projetosd.common.model.OperationType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockchainCoreTest {

    @Test
    void genesisShouldBeDeterministic() {
        Block g1 = Block.genesis();
        Block g2 = Block.genesis();

        assertEquals(g1, g2);
        assertEquals(0, g1.index());
        assertEquals("0", g1.previousHash());
        assertEquals(64, g1.hash().length());
    }

    @Test
    void validChainShouldPassValidation() {
        Block b0 = Block.genesis();
        Block b1 = Block.createNext(b0, new BlockData(
                OperationType.CADASTRO.name(), "IMV001", "Rua A, 100", "Maria Silva"
        ));
        Block b2 = Block.createNext(b1, new BlockData(
                OperationType.TRANSFERENCIA.name(), "IMV001", "Rua A, 100", "João Souza"
        ));

        ValidationResult result = BlockchainValidator.validate("blockchain1", List.of(b0, b1, b2));

        assertTrue(result.valid());
        assertEquals(3, result.totalBlocks());
        assertTrue(result.errors().isEmpty());
        assertTrue(BlockchainValidator.isValidNextBlock(b1, b2));
    }

    @Test
    void tamperedDataShouldFailValidation() {
        Block b0 = Block.genesis();
        Block b1 = Block.createNext(b0, new BlockData(
                OperationType.CADASTRO.name(), "IMV001", "Rua A, 100", "Maria Silva"
        ));
        // Altera proprietário sem recalcular hash
        Block tampered = new Block(
                b1.index(),
                b1.timestamp(),
                new BlockData(b1.data().operacao(), b1.data().imovelId(), b1.data().endereco(), "Invasor"),
                b1.previousHash(),
                b1.hash()
        );

        ValidationResult result = BlockchainValidator.validate("blockchain1", List.of(b0, tampered));

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(e -> e.contains("hash inválido")));
    }

    @Test
    void brokenPreviousHashLinkShouldFailValidation() {
        Block b0 = Block.genesis();
        Block b1 = Block.createNext(b0, new BlockData(
                OperationType.CADASTRO.name(), "IMV001", "Rua A, 100", "Maria Silva"
        ));
        BlockData data2 = new BlockData(OperationType.TRANSFERENCIA.name(), "IMV001", "Rua A, 100", "João");
        String wrongPrev = "hash_incorreto";
        String recomputedHash = HashUtil.calculateHash(2, "2026-11-25T15:00:00Z", data2, wrongPrev);
        Block b2 = new Block(2, "2026-11-25T15:00:00Z", data2, wrongPrev, recomputedHash);

        ValidationResult result = BlockchainValidator.validate("blockchain1", List.of(b0, b1, b2));

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(e -> e.contains("previousHash")));
    }

    @Test
    void outOfOrderIndexShouldFailValidation() {
        Block b0 = Block.genesis();
        BlockData data = new BlockData(OperationType.CADASTRO.name(), "IMV001", "Rua A, 100", "Maria");
        String hash = HashUtil.calculateHash(5, "2026-11-25T15:00:00Z", data, b0.hash());
        Block wrongIndex = new Block(5, "2026-11-25T15:00:00Z", data, b0.hash(), hash);

        ValidationResult result = BlockchainValidator.validate("blockchain1", List.of(b0, wrongIndex));

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(e -> e.contains("índice fora de sequência")));
    }
}
