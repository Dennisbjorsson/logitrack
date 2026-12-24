package com.logitrack.servico_entregas.exception;

import org.springframework.http.HttpStatus;
import java.time.Instant;

public record ErroResponse(int status, String message, String path, Instant timestamp) {
    public static ErroResponse de(HttpStatus status, String mensagem, String caminho) {
        return new ErroResponse(status.value(), mensagem, caminho, Instant.now());
    }
}
