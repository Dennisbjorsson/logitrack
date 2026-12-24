package com.logitrack.servico_pedidos.event;

import com.logitrack.servico_pedidos.service.PedidoService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.*;

class EntregaAtribuidaConsumerTest {
    private final PedidoService pedidos = mock(PedidoService.class);
    private final EntregaAtribuidaConsumer consumer = new EntregaAtribuidaConsumer(JsonMapper.builder().build(), pedidos);

    @Test
    void leJsonSemMetadadosDeClassesJava() {
        UUID evento = UUID.randomUUID();
        UUID pedido = UUID.randomUUID();
        UUID entregador = UUID.randomUUID();
        consumer.receber("""
            {
              "eventId": "%s",
              "eventType": "delivery-assigned",
              "orderId": "%s",
              "delivererId": "%s",
              "occurredAt": "2026-12-23T15:00:00Z"
            }
            """.formatted(evento, pedido, entregador));
        verify(pedidos).receberAtribuicao(new EntregaAtribuidaEvent(evento, "delivery-assigned",
            pedido, entregador, Instant.parse("2026-12-23T15:00:00Z")));
    }

    @Test
    void ignoraMensagemInvalidaOuIncompleta() {
        consumer.receber(null);
        consumer.receber("{");
        consumer.receber("{}");
        verifyNoInteractions(pedidos);
    }
}
