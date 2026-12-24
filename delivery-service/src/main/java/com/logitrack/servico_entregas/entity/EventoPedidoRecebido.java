package com.logitrack.servico_entregas.entity;

import com.logitrack.servico_entregas.event.PedidoEvent;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "eventos_pedido_recebidos", indexes =
    @Index(name = "idx_evento_pedido", columnList = "pedido_id,tipo,entregador_id,ocorrido_em"))
public class EventoPedidoRecebido {
    @Id
    private UUID id;
    @Column(name = "pedido_id", nullable = false)
    private UUID pedidoId;
    @Column(nullable = false, length = 40)
    private String tipo;
    @Column(nullable = false, length = 40)
    private String status;
    @Column(name = "entregador_id")
    private UUID entregadorId;
    @Column(name = "ocorrido_em", nullable = false)
    private Instant ocorridoEm;

    protected EventoPedidoRecebido() {}

    public EventoPedidoRecebido(PedidoEvent evento) {
        this.id = evento.eventId();
        this.pedidoId = evento.orderId();
        this.tipo = evento.eventType();
        this.status = evento.status();
        this.entregadorId = evento.delivererId();
        this.ocorridoEm = evento.occurredAt();
    }
}
