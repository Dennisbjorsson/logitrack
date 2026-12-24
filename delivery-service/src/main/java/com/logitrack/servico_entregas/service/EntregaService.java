package com.logitrack.servico_entregas.service;

import com.logitrack.servico_entregas.dto.EntregaResponse;
import com.logitrack.servico_entregas.dto.NotificacaoEntregaRequest;
import com.logitrack.servico_entregas.entity.*;
import com.logitrack.servico_entregas.event.EntregaAtribuidaEvent;
import com.logitrack.servico_entregas.event.PedidoEvent;
import com.logitrack.servico_entregas.exception.EntregaNaoEncontradaException;
import com.logitrack.servico_entregas.repository.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class EntregaService {
    private final EntregaRepository entregas;
    private final EventoPedidoRecebidoRepository recebidos;
    private final EventoOutboxRepository outbox;
    private final JsonMapper json;
    private final Clock relogio;

    public EntregaService(EntregaRepository entregas, EventoPedidoRecebidoRepository recebidos,
                          EventoOutboxRepository outbox, JsonMapper json, Clock relogio) {
        this.entregas = entregas;
        this.recebidos = recebidos;
        this.outbox = outbox;
        this.json = json;
        this.relogio = relogio;
    }

    @Transactional
    public void receber(PedidoEvent evento) {
        Instant agora = relogio.instant();
        // A linha também reserva pedidos cujos primeiros eventos chegaram antes da criação.
        entregas.prepararPedido(UUID.randomUUID().toString(), evento.orderId().toString(),
                evento.clientId().toString(), agora);
        Entrega entrega = entregas.bloquearPorPedidoId(evento.orderId()).orElseThrow();
        if (recebidos.existsById(evento.eventId())) {
            return;
        }
        recebidos.save(new EventoPedidoRecebido(evento));
        switch (evento.eventType()) {
            case PedidoEvent.CRIADO -> {
                if (entrega.getPedidoCriadoEm() == null) {
                    entrega.registrarCriacao(evento.clientId(), evento.occurredAt(), agora);
                }
            }
            case PedidoEvent.CANCELADO -> {
                if (entrega.getStatus() != StatusEntrega.CANCELADA) {
                    entrega.cancelar(agora);
                }
            }
            case PedidoEvent.ATRIBUIDO, PedidoEvent.STATUS_ALTERADO -> conciliar(entrega, agora);
            default -> throw new IllegalArgumentException("Tipo de evento de pedido inválido.");
        }
    }

    @Transactional
    public void tentarAtribuir(UUID pedidoId, Optional<UUID> entregadorId) {
        Instant agora = relogio.instant();
        Entrega entrega = entregas.bloquearPorPedidoId(pedidoId).orElseThrow();
        if (entrega.getStatus() != StatusEntrega.PENDENTE || entrega.getProximaTentativa() == null
                || entrega.getProximaTentativa().isAfter(agora)) {
            return;
        }
        if (entregadorId.isEmpty()) {
            entrega.adiarTentativa(agora, agora.plusSeconds(15));
            return;
        }
        UUID id = entregadorId.orElseThrow();
        entrega.selecionar(id, agora);
        var evento = new EntregaAtribuidaEvent(UUID.randomUUID(), EntregaAtribuidaEvent.TIPO,
                pedidoId, id, agora);
        registrarSaida(evento.eventId(), pedidoId, EventoOutbox.Destino.KAFKA, evento, agora);
        conciliar(entrega, agora);
    }

    private void conciliar(Entrega entrega, Instant agora) {
        UUID pedidoId = entrega.getPedidoId();
        UUID entregadorId = entrega.getEntregadorId();
        if (entrega.getStatus() == StatusEntrega.AGUARDANDO_CONFIRMACAO) {
            recebidos.buscarPrimeiraOcorrencia(pedidoId, PedidoEvent.ATRIBUIDO, entregadorId,
                    null, entrega.getPedidoCriadoEm()).ifPresent(ocorrencia -> {
                        entrega.confirmar(ocorrencia, agora);
                        var notificacao = new NotificacaoEntregaRequest(UUID.randomUUID(),
                                EntregaAtribuidaEvent.TIPO, pedidoId, entregadorId,
                                "Entregador atribuído ao pedido", ocorrencia);
                        registrarSaida(notificacao.eventId(), pedidoId, EventoOutbox.Destino.SQS,
                                notificacao, agora);
                    });
        }
        if (entrega.getStatus() == StatusEntrega.ATRIBUIDA) {
            recebidos.buscarPrimeiraOcorrencia(pedidoId, PedidoEvent.STATUS_ALTERADO, entregadorId,
                    "ENTREGUE", entrega.getConfirmadaEm()).ifPresent(ocorrencia -> entrega.concluir(agora));
        }
    }

    private void registrarSaida(UUID id, UUID pedidoId, EventoOutbox.Destino destino, Object evento, Instant agora) {
        outbox.save(new EventoOutbox(id, pedidoId, destino, json.writeValueAsString(evento), agora));
    }

    @Transactional(readOnly = true)
    public List<EntregaResponse> listar(Authentication autenticacao) {
        UUID usuario = identificar(autenticacao);
        if (temPapel(autenticacao, "ADMIN")) {
            return converter(entregas.findByPedidoCriadoEmIsNotNullOrderByDataCriacaoDescIdAsc());
        }
        boolean cliente = temPapel(autenticacao, "CLIENTE");
        boolean entregador = temPapel(autenticacao, "ENTREGADOR");
        if (cliente && entregador) {
            var proprias = entregas.findByClienteIdAndPedidoCriadoEmIsNotNullOrderByDataCriacaoDescIdAsc(usuario);
            var atribuidas = entregas.findByEntregadorIdAndConfirmadaEmIsNotNullOrderByDataCriacaoDescIdAsc(usuario);
            return java.util.stream.Stream.concat(proprias.stream(), atribuidas.stream()).distinct()
                    .sorted(java.util.Comparator.comparing(Entrega::getDataCriacao).reversed()
                            .thenComparing(Entrega::getId))
                    .map(EntregaResponse::de).toList();
        }
        if (cliente) {
            return converter(entregas.findByClienteIdAndPedidoCriadoEmIsNotNullOrderByDataCriacaoDescIdAsc(usuario));
        }
        if (entregador) {
            return converter(entregas.findByEntregadorIdAndConfirmadaEmIsNotNullOrderByDataCriacaoDescIdAsc(usuario));
        }
        throw new AccessDeniedException("Acesso à entrega não autorizado.");
    }

    @Transactional(readOnly = true)
    public EntregaResponse consultar(UUID pedidoId, Authentication autenticacao) {
        UUID usuario = identificar(autenticacao);
        boolean admin = temPapel(autenticacao, "ADMIN");
        boolean cliente = temPapel(autenticacao, "CLIENTE");
        boolean entregador = temPapel(autenticacao, "ENTREGADOR");
        if (!admin && !cliente && !entregador) {
            throw new AccessDeniedException("Acesso à entrega não autorizado.");
        }
        Entrega entrega = entregas.findByPedidoIdAndPedidoCriadoEmIsNotNull(pedidoId)
                .orElseThrow(EntregaNaoEncontradaException::new);
        if (admin || (cliente && usuario.equals(entrega.getClienteId()))
                || (entregador && entrega.getConfirmadaEm() != null && usuario.equals(entrega.getEntregadorId()))) {
            return EntregaResponse.de(entrega);
        }
        throw new AccessDeniedException("Acesso à entrega não autorizado.");
    }

    private static List<EntregaResponse> converter(List<Entrega> entregas) {
        return entregas.stream().map(EntregaResponse::de).toList();
    }

    private static UUID identificar(Authentication autenticacao) {
        if (!(autenticacao instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) {
            throw new AccessDeniedException("Identidade autenticada obrigatória.");
        }
        try {
            return UUID.fromString(jwt.getName());
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new AccessDeniedException("Identidade autenticada inválida.");
        }
    }

    private static boolean temPapel(Authentication autenticacao, String papel) {
        return autenticacao.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + papel));
    }
}
