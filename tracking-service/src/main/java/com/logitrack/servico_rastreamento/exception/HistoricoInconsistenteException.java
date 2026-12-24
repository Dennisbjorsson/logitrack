package com.logitrack.servico_rastreamento.exception;

public class HistoricoInconsistenteException extends RuntimeException {
    public HistoricoInconsistenteException() {
        super("O histórico contém eventos de criação com clientes diferentes.");
    }
}
