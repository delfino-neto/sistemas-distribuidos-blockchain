package br.projetosd.node.service;

// Lançada quando uma réplica recebe tentativa de escrita direta
public class WriteNotAllowedException extends RuntimeException {
    public WriteNotAllowedException(String message) {
        super(message);
    }
}
