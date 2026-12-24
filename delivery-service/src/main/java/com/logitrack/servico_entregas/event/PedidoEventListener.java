package com.logitrack.servico_entregas.event;

import com.logitrack.servico_entregas.exception.EventoPedidoInvalidoException;
import com.logitrack.servico_entregas.service.EntregaService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PedidoEventListener {
    private final EntregaService entregas;
    private final JsonMapper json;

    public PedidoEventListener(EntregaService entregas, JsonMapper json) {
        this.entregas = entregas;
        this.json = json;
    }

    @KafkaListener(topics = {PedidoEvent.CRIADO, PedidoEvent.ATRIBUIDO,
            PedidoEvent.CANCELADO, PedidoEvent.STATUS_ALTERADO})
    public void receber(String payload, @Header(KafkaHeaders.RECEIVED_TOPIC) String topico) {
        PedidoEvent evento;
        try {
            evento = json.readValue(payload, PedidoEvent.class);
        } catch (JacksonException ex) {
            throw new EventoPedidoInvalidoException();
        }
        if (evento == null || evento.eventId() == null || evento.orderId() == null || evento.clientId() == null
                || evento.occurredAt() == null || !topico.equals(evento.eventType())
                || evento.status() == null || evento.status().isBlank() || evento.status().length() > 40
                || (PedidoEvent.ATRIBUIDO.equals(topico) && evento.delivererId() == null)
                || (PedidoEvent.CRIADO.equals(topico) && !"CRIADO".equals(evento.status()))) {
            throw new EventoPedidoInvalidoException();
        }
        entregas.receber(evento);
    }
}
