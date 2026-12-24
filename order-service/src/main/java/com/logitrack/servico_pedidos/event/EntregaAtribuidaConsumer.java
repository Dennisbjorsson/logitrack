package com.logitrack.servico_pedidos.event;

import com.logitrack.servico_pedidos.service.PedidoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
public class EntregaAtribuidaConsumer {
    private static final Logger LOG = LoggerFactory.getLogger(EntregaAtribuidaConsumer.class);
    private final JsonMapper json;
    private final PedidoService pedidos;

    public EntregaAtribuidaConsumer(JsonMapper json, PedidoService pedidos) {
        this.json = json;
        this.pedidos = pedidos;
    }

    @KafkaListener(topics = "delivery-assigned")
    public void receber(String conteudo) {
        if (conteudo == null) {
            LOG.warn("Mensagem sem conteúdo descartada no tópico delivery-assigned.");
            return;
        }
        EntregaAtribuidaEvent evento;
        try {
            evento = json.readValue(conteudo, EntregaAtribuidaEvent.class);
        } catch (JacksonException erro) {
            LOG.warn("Mensagem com JSON inválido descartada no tópico delivery-assigned.");
            return;
        }
        if (evento == null || !evento.valido()) {
            LOG.warn("Evento fora do contrato descartado no tópico delivery-assigned.");
            return;
        }
        pedidos.receberAtribuicao(evento);
    }
}
