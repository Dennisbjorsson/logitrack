package com.logitrack.servico_autenticacao.exception;

public class ServicoUsuarioIndisponivelException extends RuntimeException {

    public ServicoUsuarioIndisponivelException() {
        super("Serviço de usuários indisponível.");
    }
}
