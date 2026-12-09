package br.projetosd.common.model;

import br.projetosd.common.crypto.HashUtil;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

// Bloco imutável da blockchain
public record Block(
        int index,
        String timestamp,
        BlockData data,
        String previousHash,
        String hash
) {
    private static final String GENESIS_TIMESTAMP = "2026-01-01T00:00:00Z";
    private static final String GENESIS_PREVIOUS_HASH = "0";

    // Bloco gênese determinístico, idêntico em todos os nós
    public static Block genesis() {
        BlockData data = new BlockData(
                OperationType.GENESIS.name(),
                "GENESIS",
                "Bloco Gênese",
                "SISTEMA"
        );
        String hash = HashUtil.calculateHash(0, GENESIS_TIMESTAMP, data, GENESIS_PREVIOUS_HASH);
        return new Block(0, GENESIS_TIMESTAMP, data, GENESIS_PREVIOUS_HASH, hash);
    }

    public static Block createNext(Block previous, BlockData data) {
        int nextIndex = previous.index() + 1;
        String now = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        String hash = HashUtil.calculateHash(nextIndex, now, data, previous.hash());
        return new Block(nextIndex, now, data, previous.hash(), hash);
    }
}
