package com.logitrack.servico_rastreamento.service;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.logitrack.servico_rastreamento.dto.EventoRastreamentoRequest;
import com.logitrack.servico_rastreamento.dto.EventoRastreamentoResponse;
import com.logitrack.servico_rastreamento.entity.EventoRastreamento;
import com.logitrack.servico_rastreamento.event.TipoEvento;
import com.logitrack.servico_rastreamento.exception.EventoConflitanteException;
import com.logitrack.servico_rastreamento.exception.HistoricoInconsistenteException;
import com.logitrack.servico_rastreamento.exception.HistoricoNaoEncontradoException;
import com.logitrack.servico_rastreamento.repository.EventoRastreamentoRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
public class RastreamentoService {
    private final EventoRastreamentoRepository repository;

    public RastreamentoService(EventoRastreamentoRepository repository) {
        this.repository = repository;
    }

    public void registrar(EventoRastreamentoRequest request) {
        EventoRastreamento novo = EventoRastreamento.registrar(request, Instant.now());
        try {
            repository.insert(novo);
        } catch (DuplicateKeyException duplicata) {
            EventoRastreamento existente = repository.findById(novo.eventoId()).orElseThrow(() -> duplicata);
            // A data de registro é atribuída localmente e não faz parte do conteúdo recebido.
            if (!EventoRastreamentoResponse.de(existente).equals(EventoRastreamentoResponse.de(novo))) {
                throw new EventoConflitanteException();
            }
        }
    }

    public List<EventoRastreamentoResponse> consultarHistorico(UUID pedidoId) {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken token)
                || !token.isAuthenticated()) {
            throw acessoNegado();
        }
        Set<String> roles = token.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        boolean admin = roles.contains("ROLE_ADMIN");
        boolean cliente = roles.contains("ROLE_CLIENTE");
        boolean entregador = roles.contains("ROLE_ENTREGADOR");
        if (!admin && !cliente && !entregador) {
            throw acessoNegado();
        }

        UUID usuario = UUID.fromString(token.getToken().getSubject());
        List<EventoRastreamento> eventos = repository
                .findByPedidoIdOrderByDataOcorrenciaAscNanosSubmilissegundoAscEventoIdAsc(pedidoId);
        Set<UUID> proprietarios = eventos.stream()
                .filter(evento -> evento.tipoEvento() == TipoEvento.CRIACAO)
                .map(EventoRastreamento::clienteId).collect(Collectors.toSet());
        if (proprietarios.isEmpty()) {
            throw new HistoricoNaoEncontradoException();
        }
        if (proprietarios.size() != 1) {
            if (admin) {
                throw new HistoricoInconsistenteException();
            }
            throw acessoNegado();
        }

        UUID proprietario = proprietarios.iterator().next();
        List<EventoRastreamento> eventosDoPedido = eventos.stream()
                .filter(evento -> proprietario.equals(evento.clienteId())).toList();
        Set<UUID> confirmados = eventosDoPedido.stream()
                .filter(evento -> evento.tipoEvento() == TipoEvento.ATRIBUICAO)
                .map(EventoRastreamento::entregadorId).collect(Collectors.toSet());
        UUID confirmado = confirmados.size() == 1 ? confirmados.iterator().next() : null;
        if (!admin && !(cliente && usuario.equals(proprietario))
                && !(entregador && usuario.equals(confirmado))) {
            throw acessoNegado();
        }

        return eventosDoPedido.stream()
                .filter(evento -> confirmado == null || evento.entregadorId() == null
                        || confirmado.equals(evento.entregadorId()))
                .map(EventoRastreamentoResponse::de).toList();
    }

    private AccessDeniedException acessoNegado() {
        return new AccessDeniedException("Você não tem acesso ao histórico deste pedido.");
    }
}
