package com.logitrack.servico_entregas.exception;

public class EventoPedidoInvalidoException extends RuntimeException {
    public EventoPedidoInvalidoException() {
        super("Evento de pedido inválido.");
    }
}
