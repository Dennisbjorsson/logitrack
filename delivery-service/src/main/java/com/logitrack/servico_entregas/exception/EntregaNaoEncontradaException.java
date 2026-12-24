package com.logitrack.servico_entregas.exception;

public class EntregaNaoEncontradaException extends RuntimeException {
    public EntregaNaoEncontradaException() {
        super("Entrega não encontrada.");
    }
}
