package com.logitrack.servico_pedidos.event;

public enum TipoEventoPedido {
    CRIADO("order-created"),
    STATUS_ALTERADO("order-status-changed"),
    CANCELADO("order-cancelled"),
    ATRIBUIDO("order-assigned");

    private final String topico;

    TipoEventoPedido(String topico) {
        this.topico = topico;
    }

    public String topico() {
        return topico;
    }
}
