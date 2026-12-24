package com.logitrack.servico_entregas.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "entregas", indexes = {
    @Index(name = "idx_entrega_tentativa", columnList = "status,proxima_tentativa"),
    @Index(name = "idx_entrega_cliente", columnList = "cliente_id"),
    @Index(name = "idx_entrega_entregador", columnList = "entregador_id")
})
public class Entrega {
    @Id
    private UUID id;
    @Column(name = "pedido_id", nullable = false, unique = true)
    private UUID pedidoId;
    @Column(name = "cliente_id", nullable = false)
    private UUID clienteId;
    @Column(name = "entregador_id")
    private UUID entregadorId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusEntrega status;
    @Column(name = "data_criacao", nullable = false, updatable = false)
    private Instant dataCriacao;
    @Column(name = "data_atualizacao", nullable = false)
    private Instant dataAtualizacao;
    @Column(name = "pedido_criado_em")
    private Instant pedidoCriadoEm;
    @Column(name = "confirmada_em")
    private Instant confirmadaEm;
    @Column(name = "proxima_tentativa")
    private Instant proximaTentativa;
    @Version
    private long versao;

    protected Entrega() {}

    public void registrarCriacao(UUID clienteId, Instant ocorrencia, Instant agora) {
        this.clienteId = clienteId;
        this.pedidoCriadoEm = ocorrencia;
        this.dataAtualizacao = agora;
        if (status == StatusEntrega.PENDENTE) {
            this.proximaTentativa = agora;
        }
    }

    public void adiarTentativa(Instant agora, Instant proxima) {
        this.proximaTentativa = proxima;
        this.dataAtualizacao = agora;
    }

    public void selecionar(UUID entregadorId, Instant agora) {
        this.entregadorId = entregadorId;
        mudarStatus(StatusEntrega.AGUARDANDO_CONFIRMACAO, agora);
    }

    public void confirmar(Instant ocorrencia, Instant agora) {
        this.confirmadaEm = ocorrencia;
        mudarStatus(StatusEntrega.ATRIBUIDA, agora);
    }

    public void cancelar(Instant agora) {
        mudarStatus(StatusEntrega.CANCELADA, agora);
    }

    public void concluir(Instant agora) {
        mudarStatus(StatusEntrega.CONCLUIDA, agora);
    }

    private void mudarStatus(StatusEntrega status, Instant agora) {
        this.status = status;
        this.proximaTentativa = null;
        this.dataAtualizacao = agora;
    }

    public UUID getId() { return id; }
    public UUID getPedidoId() { return pedidoId; }
    public UUID getClienteId() { return clienteId; }
    public UUID getEntregadorId() { return entregadorId; }
    public StatusEntrega getStatus() { return status; }
    public Instant getDataCriacao() { return dataCriacao; }
    public Instant getDataAtualizacao() { return dataAtualizacao; }
    public Instant getPedidoCriadoEm() { return pedidoCriadoEm; }
    public Instant getConfirmadaEm() { return confirmadaEm; }
    public Instant getProximaTentativa() { return proximaTentativa; }
}
