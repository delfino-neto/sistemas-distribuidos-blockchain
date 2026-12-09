package br.projetosd.web.service;

// Lançada ao tentar cadastrar um imóvel com identificador já existente
public class PropertyConflictException extends RuntimeException {
    public PropertyConflictException(String message) {
        super(message);
    }
}
