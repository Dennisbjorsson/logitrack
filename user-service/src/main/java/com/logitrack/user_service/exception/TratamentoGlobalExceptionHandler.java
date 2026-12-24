package com.logitrack.user_service.exception;

import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class TratamentoGlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(EmailDuplicadoException.class)
    ProblemDetail tratarEmailDuplicado() {
        return problema(HttpStatus.CONFLICT, "Conflito", "E-mail já cadastrado");
    }

    @ExceptionHandler(UsuarioNaoEncontradoException.class)
    ProblemDetail tratarUsuarioNaoEncontrado() {
        return problema(HttpStatus.NOT_FOUND, "Recurso não encontrado", "Usuário não encontrado");
    }

    @ExceptionHandler({SenhaInvalidaException.class, ConstraintViolationException.class})
    ProblemDetail tratarDadosInvalidos() {
        return problema(HttpStatus.BAD_REQUEST, "Solicitação inválida", "Dados da solicitação inválidos");
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    ProblemDetail tratarCredenciaisInvalidas() {
        return problema(HttpStatus.UNAUTHORIZED, "Não autenticado", "Credenciais inválidas");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail tratarAcessoNegado() {
        return problema(HttpStatus.FORBIDDEN, "Acesso negado", "Acesso negado");
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
        problema.setTitle(titulo);
        return problema;
    }
}