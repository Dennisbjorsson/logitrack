package com.logitrack.servico_pedidos.event;

import com.logitrack.servico_pedidos.entity.EventoOutbox;
import com.logitrack.servico_pedidos.entity.Pedido;
import com.logitrack.servico_pedidos.repository.EventoOutboxRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class OutboxService {
    private final EventoOutboxRepository repository;
    private final JsonMapper json;
    private final Clock relogio;

    public OutboxService(EventoOutboxRepository repository, JsonMapper json, Clock relogio) {
        this.repository = repository;
        this.json = json;
        this.relogio = relogio;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void registrar(Pedido pedido, TipoEventoPedido tipo) {
        Instant agora = relogio.instant();
        PedidoEvent evento = new PedidoEvent(UUID.randomUUID(), tipo.topico(), pedido.getId(),
            pedido.getClienteId(), pedido.getEntregadorId(), pedido.getStatus(), agora);
        repository.save(new EventoOutbox(pedido.getId(), tipo.topico(), json.writeValueAsString(evento), agora));
    }
}
