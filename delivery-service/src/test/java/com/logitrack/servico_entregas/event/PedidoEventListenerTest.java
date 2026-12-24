package com.logitrack.servico_entregas.event;

import com.logitrack.servico_entregas.exception.EventoPedidoInvalidoException;
import com.logitrack.servico_entregas.service.EntregaService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PedidoEventListenerTest {
    private final EntregaService entregas = mock(EntregaService.class);
    private final PedidoEventListener listener = new PedidoEventListener(entregas, JsonMapper.builder().build());

    @Test
    void leJsonDoContratoSemMetadadosDeClasse() {
        String json = """
                {"eventId":"a0010000-0000-0000-0000-000000000000","eventType":"order-created",
                 "orderId":"a0020000-0000-0000-0000-000000000000",
                 "clientId":"a0030000-0000-0000-0000-000000000000","delivererId":null,
                 "status":"CRIADO","occurredAt":"2026-12-23T15:30:00Z"}
                """;
        listener.receber(json, PedidoEvent.CRIADO);
        verify(entregas).receber(new PedidoEvent(UUID.fromString("a0010000-0000-0000-0000-000000000000"),
                PedidoEvent.CRIADO, UUID.fromString("a0020000-0000-0000-0000-000000000000"),
                UUID.fromString("a0030000-0000-0000-0000-000000000000"), null, "CRIADO",
                Instant.parse("2026-12-23T15:30:00Z")));
    }

    @Test
    void rejeitaEventoInvalidoSemAlterarEntregas() {
        assertThrows(EventoPedidoInvalidoException.class, () -> listener.receber("{", PedidoEvent.CRIADO));
        assertThrows(EventoPedidoInvalidoException.class, () -> listener.receber("{}", PedidoEvent.ATRIBUIDO));
        verifyNoInteractions(entregas);
    }
}
