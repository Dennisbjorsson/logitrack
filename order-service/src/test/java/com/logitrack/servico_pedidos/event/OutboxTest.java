package com.logitrack.servico_pedidos.event;

import com.logitrack.servico_pedidos.entity.EventoOutbox;
import com.logitrack.servico_pedidos.entity.Pedido;
import com.logitrack.servico_pedidos.repository.EventoOutboxRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OutboxTest {
    private static final Instant AGORA = Instant.parse("2026-12-23T15:00:00Z");

    @Mock EventoOutboxRepository repository;
    @Mock KafkaTemplate<String, String> kafka;
    @Mock PlatformTransactionManager gerenciador;

    @Test
    void registraContratoJsonComUtcENuloExplicito() {
        JsonMapper json = JsonMapper.builder().build();
        UUID cliente = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        Pedido pedido = spy(new Pedido(cliente, "Livros", "Rua A", "Rua B"));
        when(pedido.getId()).thenReturn(id);
        new OutboxService(repository, json, Clock.fixed(AGORA, ZoneOffset.UTC))
            .registrar(pedido, TipoEventoPedido.CRIADO);

        ArgumentCaptor<EventoOutbox> captura = ArgumentCaptor.forClass(EventoOutbox.class);
        verify(repository).save(captura.capture());
        EventoOutbox registro = captura.getValue();
        assertEquals(id, registro.getPedidoId());
        assertEquals("order-created", registro.getTopico());
        var evento = json.readTree(registro.getConteudo());
        assertEquals(7, evento.size());
        assertDoesNotThrow(() -> UUID.fromString(evento.get("eventId").asString()));
        assertEquals("order-created", evento.get("eventType").asString());
        assertEquals(id.toString(), evento.get("orderId").asString());
        assertEquals(cliente.toString(), evento.get("clientId").asString());
        assertTrue(evento.get("delivererId").isNull());
        assertEquals("CRIADO", evento.get("status").asString());
        assertEquals(AGORA.toString(), evento.get("occurredAt").asString());
    }

    @Test
    void falhaDeEnvioMantemEventoPendenteEAguardaNovaTentativa() {
        UUID pedido = UUID.randomUUID();
        EventoOutbox evento = new EventoOutbox(pedido, "order-created", "{}", AGORA);
        Clock relogio = mock(Clock.class);
        when(relogio.instant()).thenReturn(AGORA);
        when(repository.buscarPendentes(any(), eq(PageRequest.of(0, 20)))).thenReturn(List.of(1L));
        when(repository.bloquear(1L)).thenReturn(Optional.of(evento));
        when(gerenciador.getTransaction(any())).thenAnswer(invocacao -> new SimpleTransactionStatus());

        CompletableFuture<SendResult<String, String>> falha =
            CompletableFuture.failedFuture(new IllegalStateException("Falha simulada no Kafka."));
        when(kafka.send("order-created", pedido.toString(), "{}"))
            .thenReturn(falha, CompletableFuture.completedFuture(null));

        OutboxPublisher publisher = new OutboxPublisher(repository, kafka, new TransactionTemplate(gerenciador), relogio);
        publisher.publicarPendentes();
        assertEquals(1, evento.getTentativas());
        assertFalse(evento.pronto(AGORA.plusSeconds(1)));
        publisher.publicarPendentes();
        verify(kafka).send("order-created", pedido.toString(), "{}");

        when(relogio.instant()).thenReturn(AGORA.plusSeconds(2));
        assertTrue(evento.pronto(relogio.instant()));
        publisher.publicarPendentes();
        assertFalse(evento.pronto(AGORA.plusSeconds(3600)));
        verify(kafka, times(2)).send("order-created", pedido.toString(), "{}");
        verify(gerenciador, times(3)).commit(any());
    }
}
