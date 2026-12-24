package com.logitrack.servico_pedidos.entity;

import com.logitrack.servico_pedidos.exception.ConflitoPedidoException;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "pedidos", indexes = {
    @Index(columnList = "cliente_id"), @Index(columnList = "entregador_id")
})
public class Pedido {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "cliente_id", nullable = false, updatable = false)
    private UUID clienteId;
    @Column(name = "entregador_id")
    private UUID entregadorId;
    @Column(nullable = false, length = 1000)
    private String descricao;
    @Column(nullable = false, length = 500)
    private String enderecoColeta;
    @Column(nullable = false, length = 500)
    private String enderecoEntrega;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusPedido status = StatusPedido.CRIADO;
    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant dataCriacao;
    @UpdateTimestamp
    @Column(nullable = false)
    private Instant dataAtualizacao;
    @Version
    private Long versao;

    protected Pedido() {}

    public Pedido(UUID clienteId, String descricao, String enderecoColeta, String enderecoEntrega) {
        this.clienteId = clienteId;
        this.descricao = descricao;
        this.enderecoColeta = enderecoColeta;
        this.enderecoEntrega = enderecoEntrega;
    }

    public void alterarStatus(StatusPedido destino) {
        boolean permitida = switch (status) {
            case CRIADO -> destino == StatusPedido.COLETADO || destino == StatusPedido.CANCELADO;
            case COLETADO -> destino == StatusPedido.EM_ROTA;
            case EM_ROTA -> destino == StatusPedido.ENTREGUE;
            case ENTREGUE, CANCELADO -> false;
        };
        if (!permitida) {
            throw new ConflitoPedidoException("Transição de %s para %s não permitida.".formatted(status, destino));
        }
        if (destino == StatusPedido.COLETADO && entregadorId == null) {
            throw new ConflitoPedidoException("Atribua um entregador antes da coleta.");
        }
        status = destino;
    }

    public boolean atribuirEntregador(UUID novoEntregadorId) {
        if (status == StatusPedido.CANCELADO || status == StatusPedido.ENTREGUE) {
            throw new ConflitoPedidoException("O pedido está em um estado definitivo.");
        }
        if (novoEntregadorId.equals(entregadorId)) {
            return false;
        }
        if (entregadorId != null) {
            throw new ConflitoPedidoException("O pedido já possui outro entregador.");
        }
        entregadorId = novoEntregadorId;
        return true;
    }

    public UUID getId() { return id; }
    public UUID getClienteId() { return clienteId; }
    public UUID getEntregadorId() { return entregadorId; }
    public String getDescricao() { return descricao; }
    public String getEnderecoColeta() { return enderecoColeta; }
    public String getEnderecoEntrega() { return enderecoEntrega; }
    public StatusPedido getStatus() { return status; }
    public Instant getDataCriacao() { return dataCriacao; }
    public Instant getDataAtualizacao() { return dataAtualizacao; }
}
