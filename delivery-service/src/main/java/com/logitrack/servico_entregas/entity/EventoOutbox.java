package com.logitrack.servico_entregas.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "eventos_outbox", indexes =
    @Index(name = "idx_outbox_tentativa", columnList = "finalizado_em,proxima_tentativa"))
public class EventoOutbox {
    public enum Destino { KAFKA, SQS }

    @Id
    private UUID id;
    @Column(name = "pedido_id", nullable = false)
    private UUID pedidoId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Destino destino;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;
    @Column(name = "proxima_tentativa", nullable = false)
    private Instant proximaTentativa;
    @Column(name = "finalizado_em")
    private Instant finalizadoEm;
    private int tentativas;

    protected EventoOutbox() {}

    public EventoOutbox(UUID id, UUID pedidoId, Destino destino, String payload, Instant agora) {
        this.id = id;
        this.pedidoId = pedidoId;
        this.destino = destino;
        this.payload = payload;
        this.proximaTentativa = agora;
    }

    public void finalizar(Instant agora) {
        finalizadoEm = agora;
    }

    public void reagendar(Instant agora) {
        tentativas = Math.min(tentativas + 1, 7);
        proximaTentativa = agora.plusSeconds(Math.min(300, 5L << (tentativas - 1)));
    }

    public UUID getId() { return id; }
    public UUID getPedidoId() { return pedidoId; }
    public Destino getDestino() { return destino; }
    public String getPayload() { return payload; }
    public Instant getProximaTentativa() { return proximaTentativa; }
    public Instant getFinalizadoEm() { return finalizadoEm; }
}
