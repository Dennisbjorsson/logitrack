package com.logitrack.servico_autenticacao.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class AutenticacaoExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail tratarValidacao(MethodArgumentNotValidException exception) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Revise os dados de autenticação.");
        problema.setTitle("Requisição inválida");
        problema.setProperty("erros", exception.getBindingResult().getFieldErrors().stream()
                .map(erro -> new CampoInvalido(erro.getField(), erro.getDefaultMessage()))
                .toList());
        return problema;
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, HttpMediaTypeNotSupportedException.class})
    ProblemDetail tratarRequisicaoInvalida() {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Envie e-mail e senha em um objeto JSON.");
        problema.setTitle("Requisição inválida");
        return problema;
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    ProblemDetail tratarCredenciaisInvalidas(CredenciaisInvalidasException exception) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, exception.getMessage());
        problema.setTitle("Credenciais inválidas");
        return problema;
    }

    @ExceptionHandler(ServicoUsuarioIndisponivelException.class)
    ProblemDetail tratarServicoIndisponivel(ServicoUsuarioIndisponivelException exception) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
        problema.setTitle("Serviço de usuários indisponível");
        return problema;
    }

    record CampoInvalido(String campo, String mensagem) {
    }
}
