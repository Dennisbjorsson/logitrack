package com.logitrack.servico_entregas.service;

import com.logitrack.servico_entregas.entity.*;
import com.logitrack.servico_entregas.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PublicadorOutboxServiceTest {
    private static final String FILA = "http://localstack:4566/000000000000/delivery-notifications";
    private final Instant agora = Instant.parse("2026-12-23T15:30:00Z");
    private final UUID pedido = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();
    private final String payload = "{\"eventId\":\"" + id + "\"}";
    private final EntregaRepository entregas = mock(EntregaRepository.class);
    private final EventoOutboxRepository outbox = mock(EventoOutboxRepository.class);
    private final Entrega entrega = mock(Entrega.class);
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    private final SqsClient sqs = mock(SqsClient.class);

    @BeforeEach
    void preparar() {
        when(entregas.bloquearPorPedidoId(pedido)).thenReturn(Optional.of(entrega));
        when(entrega.getStatus()).thenReturn(StatusEntrega.AGUARDANDO_CONFIRMACAO);
    }

    @Test
    void publicaKafkaComChaveDoPedidoEAguardaConfirmacaoDoBroker() {
        var evento = registrar(EventoOutbox.Destino.KAFKA);
        when(kafka.send("delivery-assigned", pedido.toString(), payload))
                .thenReturn(CompletableFuture.completedFuture(null));
        publicador(agora).publicar(id, pedido);
        verify(kafka).send("delivery-assigned", pedido.toString(), payload);
        verifyNoInteractions(sqs);
        assertEquals(agora, evento.getFinalizadoEm());
    }

    @Test
    void republicaKafkaComMesmoEventoQuandoBrokerFalha() {
        var evento = registrar(EventoOutbox.Destino.KAFKA);
        when(kafka.send("delivery-assigned", pedido.toString(), payload))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("Kafka indisponível")))
                .thenReturn(CompletableFuture.completedFuture(null));
        publicador(agora).publicar(id, pedido);
        assertNull(evento.getFinalizadoEm());
        assertEquals(agora.plusSeconds(5), evento.getProximaTentativa());
        publicador(agora.plusSeconds(4)).publicar(id, pedido);
        verify(kafka, times(1)).send("delivery-assigned", pedido.toString(), payload);
        publicador(agora.plusSeconds(5)).publicar(id, pedido);
        verify(kafka, times(2)).send("delivery-assigned", pedido.toString(), payload);
        assertEquals(agora.plusSeconds(5), evento.getFinalizadoEm());
    }

    @Test
    void encerraPublicacaoKafkaPendenteSeEntregaFoiCancelada() {
        var evento = registrar(EventoOutbox.Destino.KAFKA);
        when(entrega.getStatus()).thenReturn(StatusEntrega.CANCELADA);
        publicador(agora).publicar(id, pedido);
        verifyNoInteractions(kafka, sqs);
        assertEquals(agora, evento.getFinalizadoEm());
    }

    @Test
    void enviaNotificacaoSqsMaiorQue255BytesERepeteComMesmoCorpoAposFalha() {
        String notificacao = """
                {"eventId":"%s","eventType":"delivery-assigned","message":"%s"}
                """.formatted(id, "🚚".repeat(70));
        assertTrue(notificacao.length() < 255);
        assertTrue(notificacao.getBytes(StandardCharsets.UTF_8).length > 255);
        var evento = new EventoOutbox(id, pedido, EventoOutbox.Destino.SQS, notificacao, agora);
        when(outbox.findById(id)).thenReturn(Optional.of(evento));
        List<SendMessageRequest> pedidos = new ArrayList<>();
        when(sqs.sendMessage(org.mockito.ArgumentMatchers.<Consumer<SendMessageRequest.Builder>>any()))
                .thenAnswer(invocacao -> {
                    Consumer<SendMessageRequest.Builder> configurar = invocacao.getArgument(0);
                    var builder = SendMessageRequest.builder();
                    configurar.accept(builder);
                    pedidos.add(builder.build());
                    if (pedidos.size() == 1) {
                        throw SdkClientException.create("SQS indisponível");
                    }
                    return SendMessageResponse.builder().messageId("mensagem").build();
                });
        publicador(agora).publicar(id, pedido);
        assertNull(evento.getFinalizadoEm());
        publicador(agora.plusSeconds(5)).publicar(id, pedido);
        assertEquals(2, pedidos.size());
        assertEquals(FILA, pedidos.getFirst().queueUrl());
        assertArrayEquals(notificacao.getBytes(StandardCharsets.UTF_8),
                pedidos.getFirst().messageBody().getBytes(StandardCharsets.UTF_8));
        assertEquals(pedidos.getFirst(), pedidos.getLast());
        assertEquals(agora.plusSeconds(5), evento.getFinalizadoEm());
        verifyNoInteractions(kafka);
    }

    private EventoOutbox registrar(EventoOutbox.Destino destino) {
        var evento = new EventoOutbox(id, pedido, destino, payload, agora);
        when(outbox.findById(id)).thenReturn(Optional.of(evento));
        return evento;
    }

    private PublicadorOutboxService publicador(Instant instante) {
        return new PublicadorOutboxService(entregas, outbox, kafka, sqs, FILA,
                Clock.fixed(instante, ZoneOffset.UTC));
    }
}
