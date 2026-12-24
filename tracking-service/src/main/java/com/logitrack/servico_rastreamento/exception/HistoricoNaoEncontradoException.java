package com.logitrack.servico_rastreamento.exception;

public class HistoricoNaoEncontradoException extends RuntimeException {
    public HistoricoNaoEncontradoException() {
        super("O evento de criação do pedido não foi encontrado.");
    }
}
