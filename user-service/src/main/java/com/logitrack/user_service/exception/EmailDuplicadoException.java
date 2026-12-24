package com.logitrack.user_service.exception;

public class EmailDuplicadoException extends RuntimeException {

    public EmailDuplicadoException() {
        super("E-mail já cadastrado");
    }

    public EmailDuplicadoException(Throwable causa) {
        super("E-mail já cadastrado", causa);
    }
}
