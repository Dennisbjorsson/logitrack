package com.logitrack.servico_rastreamento.event;

public enum TipoEvento {
    CRIACAO("order-created"),
    ATRIBUICAO("order-assigned"),
    ALTERACAO_STATUS("order-status-changed"),
    CANCELAMENTO("order-cancelled");

    private final String topico;

    TipoEvento(String topico) {
        this.topico = topico;
    }

    public String topico() {
        return topico;
    }
}
