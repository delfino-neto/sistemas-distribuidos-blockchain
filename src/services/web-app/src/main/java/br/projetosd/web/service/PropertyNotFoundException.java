package br.projetosd.web.service;

// Lançada quando o imóvel solicitado não existe na blockchain
public class PropertyNotFoundException extends RuntimeException {
    public PropertyNotFoundException(String message) {
        super(message);
    }
}
