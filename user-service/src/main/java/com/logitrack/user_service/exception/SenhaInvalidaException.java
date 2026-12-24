package com.logitrack.user_service.exception;

public class SenhaInvalidaException extends IllegalArgumentException {

    public SenhaInvalidaException() {
        super("A senha deve ter no máximo 72 bytes em UTF-8");
    }
}
