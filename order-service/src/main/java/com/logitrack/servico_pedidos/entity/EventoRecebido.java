package com.logitrack.servico_pedidos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.util.UUID;

@Entity
@Table(name = "eventos_recebidos")
public class EventoRecebido {
    @Id
    private UUID id;
    @Version
    private Long versao;

    protected EventoRecebido() {}

    public EventoRecebido(UUID id) {
        this.id = id;
    }
}
