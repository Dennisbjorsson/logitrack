package com.logitrack.servico_rastreamento.exception;

public class EventoInvalidoException extends RuntimeException {
    public EventoInvalidoException(String mensagem) {
        super(mensagem);
    }
}
