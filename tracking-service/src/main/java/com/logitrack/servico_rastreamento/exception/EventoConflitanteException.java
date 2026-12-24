package com.logitrack.servico_rastreamento.exception;

public class EventoConflitanteException extends RuntimeException {
    public EventoConflitanteException() {
        super("O identificador do evento já está associado a outro conteúdo.");
    }
}
