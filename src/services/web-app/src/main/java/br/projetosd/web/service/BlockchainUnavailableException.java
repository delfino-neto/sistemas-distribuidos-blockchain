package br.projetosd.web.service;

// Lançada quando o coordenador ou o cluster da blockchain está indisponível
public class BlockchainUnavailableException extends RuntimeException {
    public BlockchainUnavailableException(String message) {
        super(message);
    }
}
