package com.logitrack.servico_rastreamento.event;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.logitrack.servico_rastreamento.dto.EventoRastreamentoRequest;
import com.logitrack.servico_rastreamento.entity.StatusPedido;
import com.logitrack.servico_rastreamento.exception.EventoConflitanteException;
import com.logitrack.servico_rastreamento.exception.EventoInvalidoException;
import com.logitrack.servico_rastreamento.service.RastreamentoService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.kafka.annotation.KafkaListener;

@ExtendWith(MockitoExtension.class)
class RastreamentoConsumerTest {
    private static final UUID EVENTO = UUID.randomUUID();
    private static final UUID PEDIDO = UUID.randomUUID();
    private static final UUID CLIENTE = UUID.randomUUID();
    private static final UUID ENTREGADOR = UUID.randomUUID();

    @Mock
    RastreamentoService service;

    @Test
    void escutaSomenteOsQuatroTopicosDoServicoDePedidos() throws NoSuchMethodException {
        KafkaListener listener = RastreamentoConsumer.class.getMethod("consumir", ConsumerRecord.class)
                .getAnnotation(KafkaListener.class);
        assertEquals(Set.of("order-created", "order-assigned", "order-status-changed", "order-cancelled"),
                Set.of(listener.topics()));
    }

    @ParameterizedTest
    @CsvSource({
            "order-created, CRIACAO, CRIADO, false",
            "order-assigned, ATRIBUICAO, CRIADO, true",
            "order-status-changed, ALTERACAO_STATUS, EM_ROTA, true",
            "order-cancelled, CANCELAMENTO, CANCELADO, false"
    })
    void consomeEventoValido(String topico, TipoEvento tipo, StatusPedido status, boolean comEntregador) {
        UUID entregador = comEntregador ? ENTREGADOR : null;
        new RastreamentoConsumer(service).consumir(registro(topico, json(topico, status.name(), entregador)));

        verify(service).registrar(new EventoRastreamentoRequest(EVENTO, PEDIDO, CLIENTE, entregador, tipo, status,
                Instant.parse("2026-12-23T15:30:00Z")));
    }

    @Test
    void rejeitaTopicoDivergenteTipoIncorretoUuidInvalidoStatusDesconhecidoEDataForaDeUtc() {
        String valido = json("order-created", "CRIADO", null);
        var consumer = new RastreamentoConsumer(service);
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(registro("order-assigned", valido)));
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(registro("order-created",
                valido.replace("\"" + EVENTO + "\"", "123"))));
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(registro("order-created",
                valido.replace(EVENTO.toString(), "1-1-1-1-1"))));
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(registro("order-created",
                valido.replace("CRIADO", "ATRIBUIDO"))));
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(registro("order-created",
                valido.replace("00Z", "00+03:00"))));
        verifyNoInteractions(service);
    }

    @Test
    void rejeitaAtribuicaoSemEntregadorEJsonMalformado() {
        var consumer = new RastreamentoConsumer(service);
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(
                registro("order-assigned", json("order-assigned", "CRIADO", null))));
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(registro("order-created", "{")));
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(
                registro("order-created", json("order-created", "CRIADO", null) + "{}")));
        assertThrows(EventoInvalidoException.class, () -> consumer.consumir(
                new ConsumerRecord<>("order-created", 0, 0, null, new byte[] {(byte) 0xFF})));
        verifyNoInteractions(service);
    }

    @Test
    void propagaFalhaDoMongoEConflitoAoTratadorKafka() {
        var consumer = new RastreamentoConsumer(service);
        var mensagem = registro("order-created", json("order-created", "CRIADO", null));
        doThrow(new DataAccessResourceFailureException("MongoDB indisponível."))
                .doThrow(new EventoConflitanteException()).doNothing().when(service).registrar(any());

        assertThrows(DataAccessResourceFailureException.class, () -> consumer.consumir(mensagem));
        assertThrows(EventoConflitanteException.class, () -> consumer.consumir(mensagem));
        assertDoesNotThrow(() -> consumer.consumir(mensagem));
    }

    private ConsumerRecord<String, byte[]> registro(String topico, String conteudo) {
        return new ConsumerRecord<>(topico, 0, 0, null, conteudo.getBytes(StandardCharsets.UTF_8));
    }

    private String json(String tipo, String status, UUID entregador) {
        return """
                {"eventId":"%s","orderId":"%s","clientId":"%s","delivererId":%s,
                 "eventType":"%s","status":"%s","occurredAt":"2026-12-23T15:30:00Z"}
                """.formatted(EVENTO, PEDIDO, CLIENTE, entregador == null ? "null" : "\"" + entregador + "\"",
                tipo, status);
    }
}
