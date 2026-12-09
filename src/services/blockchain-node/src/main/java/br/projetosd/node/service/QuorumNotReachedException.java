package br.projetosd.node.service;

// Lançada quando uma escrita não atinge maioria (coordenador + ao menos 1 réplica)
public class QuorumNotReachedException extends RuntimeException {
    public QuorumNotReachedException(String message) {
        super(message);
    }
}
