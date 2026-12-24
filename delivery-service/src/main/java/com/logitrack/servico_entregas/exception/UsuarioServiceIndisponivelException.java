package com.logitrack.servico_entregas.exception;

public class UsuarioServiceIndisponivelException extends RuntimeException {
    public UsuarioServiceIndisponivelException() {
        super("Não foi possível consultar os entregadores no serviço de usuários.");
    }
}
