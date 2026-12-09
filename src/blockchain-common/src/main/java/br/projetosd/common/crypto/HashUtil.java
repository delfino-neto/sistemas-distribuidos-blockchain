package br.projetosd.common.crypto;

import br.projetosd.common.model.Block;
import br.projetosd.common.model.BlockData;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

// Gera hash SHA-256 determinístico para blocos
public final class HashUtil {

    private HashUtil() {
    }

    public static String calculateHash(int index, String timestamp, BlockData data, String previousHash) {
        String payload = buildCanonicalPayload(index, timestamp, data, previousHash);
        return sha256Hex(payload);
    }

    public static String calculateHash(Block block) {
        return calculateHash(block.index(), block.timestamp(), block.data(), block.previousHash());
    }

    private static String buildCanonicalPayload(int index, String timestamp, BlockData data, String previousHash) {
        String operacao = data != null ? safe(data.operacao()) : "";
        String imovelId = data != null ? safe(data.imovelId()) : "";
        String endereco = data != null ? safe(data.endereco()) : "";
        String proprietario = data != null ? safe(data.proprietario()) : "";

        return "index=" + index
                + "|timestamp=" + safe(timestamp)
                + "|previousHash=" + safe(previousHash)
                + "|operacao=" + operacao
                + "|imovelId=" + imovelId
                + "|endereco=" + endereco
                + "|proprietario=" + proprietario;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algoritmo SHA-256 indisponível", e);
        }
    }

    private static String safe(String value) {
        return value != null ? value : "";
    }
}
