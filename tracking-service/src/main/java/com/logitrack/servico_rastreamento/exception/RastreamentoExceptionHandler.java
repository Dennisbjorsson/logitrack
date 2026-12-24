package com.logitrack.servico_rastreamento.exception;

import com.logitrack.servico_rastreamento.dto.ErroResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class RastreamentoExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(RastreamentoExceptionHandler.class);

    @ExceptionHandler(HistoricoNaoEncontradoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    ErroResponse historicoInexistente(HistoricoNaoEncontradoException erro) {
        return new ErroResponse(erro.getMessage());
    }

    @ExceptionHandler(HistoricoInconsistenteException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    ErroResponse historicoInconsistente(HistoricoInconsistenteException erro) {
        return new ErroResponse(erro.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    ErroResponse acessoNegado(AccessDeniedException erro) {
        return new ErroResponse(erro.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErroResponse identificadorInvalido() {
        return new ErroResponse("O identificador do pedido deve ser um UUID válido.");
    }

    @ExceptionHandler(DataAccessException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    ErroResponse persistenciaIndisponivel(DataAccessException erro) {
        LOG.warn("Falha ao consultar o histórico no MongoDB.", erro);
        return new ErroResponse("O histórico está temporariamente indisponível.");
    }
}
