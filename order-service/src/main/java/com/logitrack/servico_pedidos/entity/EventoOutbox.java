package com.logitrack.servico_pedidos.entity;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "eventos_outbox", indexes = {
    @Index(columnList = "publicado_em, proxima_tentativa"),
    @Index(columnList = "pedido_id, publicado_em, id")
})
public class EventoOutbox {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "pedido_id", nullable = false)
    private UUID pedidoId;
    @Column(nullable = false)
    private String topico;
    @Column(nullable = false, length = 2048)
    private String conteudo;
    @Column(nullable = false)
    private int tentativas;
    @Column(name = "proxima_tentativa", nullable = false)
    private Instant proximaTentativa;
    @Column(name = "publicado_em")
    private Instant publicadoEm;

    protected EventoOutbox() {}

    public EventoOutbox(UUID pedidoId, String topico, String conteudo, Instant proximaTentativa) {
        this.pedidoId = pedidoId;
        this.topico = topico;
        this.conteudo = conteudo;
        this.proximaTentativa = proximaTentativa;
    }

    public boolean pronto(Instant agora) {
        return publicadoEm == null && !proximaTentativa.isAfter(agora);
    }

    public void registrarFalha(Instant agora) {
        tentativas++;
        proximaTentativa = agora.plusSeconds(Math.min(300, 1L << Math.min(tentativas, 9)));
    }

    public void confirmarPublicacao(Instant agora) {
        publicadoEm = agora;
    }

    public UUID getPedidoId() { return pedidoId; }
    public String getTopico() { return topico; }
    public String getConteudo() { return conteudo; }
    public int getTentativas() { return tentativas; }
}
