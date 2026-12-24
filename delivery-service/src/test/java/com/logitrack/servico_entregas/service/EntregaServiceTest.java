package com.logitrack.servico_entregas.service;

import com.logitrack.servico_entregas.entity.*;
import com.logitrack.servico_entregas.event.PedidoEvent;
import com.logitrack.servico_entregas.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tools.jackson.databind.json.JsonMapper;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EntregaServiceTest {
    private final UUID pedido = UUID.randomUUID();
    private final UUID cliente = UUID.randomUUID();
    private final UUID entregador = UUID.randomUUID();
    private final Instant agora = Instant.parse("2026-12-23T15:30:00Z");
    private final EntregaRepository entregas = mock(EntregaRepository.class);
    private final EventoPedidoRecebidoRepository recebidos = mock(EventoPedidoRecebidoRepository.class);
    private final EventoOutboxRepository outbox = mock(EventoOutboxRepository.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final EntregaService servico = new EntregaService(entregas, recebidos, outbox, json,
            Clock.fixed(agora, ZoneOffset.UTC));
    private Entrega entrega;

    @BeforeEach
    void preparar() throws ReflectiveOperationException {
        var construtor = Entrega.class.getDeclaredConstructor();
        construtor.setAccessible(true);
        entrega = construtor.newInstance();
        preencher("id", UUID.randomUUID());
        preencher("pedidoId", pedido);
        preencher("status", StatusEntrega.PENDENTE);
        preencher("dataCriacao", agora);
        when(entregas.bloquearPorPedidoId(pedido)).thenReturn(Optional.of(entrega));
        when(entregas.findByPedidoIdAndPedidoCriadoEmIsNotNull(pedido)).thenReturn(Optional.of(entrega));
    }

    @Test
    void gravaCriacaoPendenteParaProcessamentoDuravel() {
        criar();
        assertEquals(cliente, entrega.getClienteId());
        assertEquals(StatusEntrega.PENDENTE, entrega.getStatus());
        assertNull(entrega.getEntregadorId());
        assertEquals(agora, entrega.getProximaTentativa());
        verify(entregas).prepararPedido(anyString(), eq(pedido.toString()), eq(cliente.toString()), eq(agora));
        verify(recebidos).save(any(EventoPedidoRecebido.class));
        verifyNoInteractions(outbox);
    }

    @Test
    void ignoraEventosDuplicadosEOutraCriacaoDoMesmoPedido() {
        PedidoEvent evento = evento(PedidoEvent.CRIADO, "CRIADO", null, agora);
        servico.receber(evento);
        when(recebidos.existsById(evento.eventId())).thenReturn(true);
        servico.receber(evento);
        verify(recebidos, times(1)).save(any(EventoPedidoRecebido.class));
        servico.receber(new PedidoEvent(UUID.randomUUID(), PedidoEvent.CRIADO, pedido, UUID.randomUUID(),
                null, "CRIADO", agora.plusSeconds(1)));
        assertEquals(cliente, entrega.getClienteId());
        assertEquals(agora, entrega.getPedidoCriadoEm());
    }

    @Test
    void selecionaEGravaEventoKafkaComDataIso() {
        selecionar();
        assertEquals(StatusEntrega.AGUARDANDO_CONFIRMACAO, entrega.getStatus());
        assertEquals(entregador, entrega.getEntregadorId());
        servico.tentarAtribuir(pedido, Optional.of(UUID.randomUUID()));
        var registro = org.mockito.ArgumentCaptor.forClass(EventoOutbox.class);
        verify(outbox).save(registro.capture());
        var evento = registro.getValue();
        var payload = json.readTree(evento.getPayload());
        assertEquals(EventoOutbox.Destino.KAFKA, evento.getDestino());
        assertEquals(evento.getId().toString(), payload.get("eventId").asString());
        assertEquals("delivery-assigned", payload.get("eventType").asString());
        assertEquals(pedido.toString(), payload.get("orderId").asString());
        assertEquals(entregador.toString(), payload.get("delivererId").asString());
        assertEquals(agora.toString(), payload.get("occurredAt").asString());
    }

    @Test
    void reagendaQuandoConsultaNaoForneceEntregador() {
        criar();
        servico.tentarAtribuir(pedido, Optional.empty());
        servico.tentarAtribuir(pedido, Optional.of(entregador));
        assertEquals(StatusEntrega.PENDENTE, entrega.getStatus());
        assertEquals(agora.plusSeconds(15), entrega.getProximaTentativa());
        verifyNoInteractions(outbox);
    }

    @Test
    void confirmaSomenteEntregadorSelecionadoEGravaUmaNotificacao() {
        selecionar();
        servico.receber(evento(PedidoEvent.ATRIBUIDO, "ATRIBUIDO", UUID.randomUUID(), agora));
        assertEquals(StatusEntrega.AGUARDANDO_CONFIRMACAO, entrega.getStatus());
        confirmar();
        servico.receber(evento(PedidoEvent.ATRIBUIDO, "ATRIBUIDO", entregador, agora));
        assertEquals(StatusEntrega.ATRIBUIDA, entrega.getStatus());
        var registro = org.mockito.ArgumentCaptor.forClass(EventoOutbox.class);
        verify(outbox, times(2)).save(registro.capture());
        var notificacao = registro.getAllValues().get(1);
        var payload = json.readTree(notificacao.getPayload());
        assertEquals(EventoOutbox.Destino.SQS, notificacao.getDestino());
        assertEquals("Entregador atribuído ao pedido", payload.get("message").asString());
        assertEquals(notificacao.getId().toString(), payload.get("eventId").asString());
    }

    @Test
    void conciliaConfirmacaoEConclusaoRecebidasAntesDaCriacao() {
        servico.receber(evento(PedidoEvent.STATUS_ALTERADO, "ENTREGUE", entregador, agora.plusSeconds(2)));
        servico.receber(evento(PedidoEvent.ATRIBUIDO, "ATRIBUIDO", entregador, agora.plusSeconds(1)));
        when(recebidos.buscarPrimeiraOcorrencia(pedido, PedidoEvent.ATRIBUIDO, entregador, null, agora))
                .thenReturn(Optional.of(agora.plusSeconds(1)));
        when(recebidos.buscarPrimeiraOcorrencia(pedido, PedidoEvent.STATUS_ALTERADO, entregador,
                "ENTREGUE", agora.plusSeconds(1))).thenReturn(Optional.of(agora.plusSeconds(2)));
        selecionar();
        assertEquals(StatusEntrega.CONCLUIDA, entrega.getStatus());
        verify(outbox, times(2)).save(any(EventoOutbox.class));
    }

    @Test
    void preservaCancelamentoRecebidoAntesDaCriacao() {
        servico.receber(evento(PedidoEvent.CANCELADO, "CANCELADO", null, agora.plusSeconds(1)));
        selecionar();
        confirmar();
        assertEquals(StatusEntrega.CANCELADA, entrega.getStatus());
        assertNull(entrega.getEntregadorId());
        assertEquals(cliente, entrega.getClienteId());
        verifyNoInteractions(outbox);
    }

    @Test
    void concluiSomenteComStatusEntregueECancelamentoPrevaleceSobreEventosAtrasados() {
        selecionar();
        confirmar();
        servico.receber(evento(PedidoEvent.STATUS_ALTERADO, "EM_TRANSITO", entregador, agora));
        assertEquals(StatusEntrega.ATRIBUIDA, entrega.getStatus());
        when(recebidos.buscarPrimeiraOcorrencia(pedido, PedidoEvent.STATUS_ALTERADO, entregador,
                "ENTREGUE", agora)).thenReturn(Optional.of(agora.plusSeconds(1)));
        servico.receber(evento(PedidoEvent.STATUS_ALTERADO, "ENTREGUE", entregador, agora.plusSeconds(1)));
        assertEquals(StatusEntrega.CONCLUIDA, entrega.getStatus());
        servico.receber(evento(PedidoEvent.CANCELADO, "CANCELADO", entregador, agora.plusSeconds(2)));
        confirmar();
        assertEquals(StatusEntrega.CANCELADA, entrega.getStatus());
    }

    @Test
    void aplicaPapelEPropriedadeNaConsulta() {
        selecionar();
        assertEquals(pedido, servico.consultar(pedido, autenticacao(UUID.randomUUID(), "ADMIN")).orderId());
        assertEquals(pedido, servico.consultar(pedido, autenticacao(cliente, "CLIENTE")).orderId());
        assertThrows(AccessDeniedException.class,
                () -> servico.consultar(pedido, autenticacao(UUID.randomUUID(), "CLIENTE")));
        assertThrows(AccessDeniedException.class,
                () -> servico.consultar(pedido, autenticacao(entregador, "ENTREGADOR")));
        confirmar();
        assertEquals(pedido, servico.consultar(pedido, autenticacao(entregador, "ENTREGADOR")).orderId());
        assertThrows(AccessDeniedException.class,
                () -> servico.consultar(pedido, autenticacao(UUID.randomUUID(), "ENTREGADOR")));
        assertThrows(AccessDeniedException.class,
                () -> servico.consultar(pedido, autenticacao(cliente, "OUTRO")));
    }

    @Test
    void listaApenasRegistrosDoEscopoAutorizado() {
        criar();
        when(entregas.findByPedidoCriadoEmIsNotNullOrderByDataCriacaoDescIdAsc()).thenReturn(List.of(entrega));
        when(entregas.findByClienteIdAndPedidoCriadoEmIsNotNullOrderByDataCriacaoDescIdAsc(cliente))
                .thenReturn(List.of(entrega));
        when(entregas.findByEntregadorIdAndConfirmadaEmIsNotNullOrderByDataCriacaoDescIdAsc(entregador))
                .thenReturn(List.of());
        assertEquals(1, servico.listar(autenticacao(cliente, "CLIENTE")).size());
        assertEquals(1, servico.listar(autenticacao(cliente, "ADMIN")).size());
        assertTrue(servico.listar(autenticacao(entregador, "ENTREGADOR")).isEmpty());
        assertThrows(AccessDeniedException.class, () -> servico.listar(autenticacao(cliente, "OUTRO")));
    }

    private void preencher(String nome, Object valor) throws ReflectiveOperationException {
        var campo = Entrega.class.getDeclaredField(nome);
        campo.setAccessible(true);
        campo.set(entrega, valor);
    }

    private void criar() {
        servico.receber(evento(PedidoEvent.CRIADO, "CRIADO", null, agora));
    }

    private void selecionar() {
        criar();
        servico.tentarAtribuir(pedido, Optional.of(entregador));
    }

    private void confirmar() {
        when(recebidos.buscarPrimeiraOcorrencia(pedido, PedidoEvent.ATRIBUIDO, entregador, null, agora))
                .thenReturn(Optional.of(agora));
        servico.receber(evento(PedidoEvent.ATRIBUIDO, "ATRIBUIDO", entregador, agora));
    }

    private PedidoEvent evento(String tipo, String status, UUID vinculado, Instant quando) {
        return new PedidoEvent(UUID.randomUUID(), tipo, pedido, cliente, vinculado, status, quando);
    }

    private JwtAuthenticationToken autenticacao(UUID id, String papel) {
        var jwt = Jwt.withTokenValue("teste").header("alg", "RS256").subject(id.toString()).build();
        return new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_" + papel)));
    }
}
