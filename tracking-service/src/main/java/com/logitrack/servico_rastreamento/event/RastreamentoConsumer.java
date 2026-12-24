package com.logitrack.servico_rastreamento.event;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.UUID;

import com.logitrack.servico_rastreamento.dto.EventoRastreamentoRequest;
import com.logitrack.servico_rastreamento.entity.StatusPedido;
import com.logitrack.servico_rastreamento.exception.EventoInvalidoException;
import com.logitrack.servico_rastreamento.service.RastreamentoService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RastreamentoConsumer {
    private final RastreamentoService service;
    private final JsonMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .build();

    public RastreamentoConsumer(RastreamentoService service) {
        this.service = service;
    }

    @KafkaListener(topics = {"order-created", "order-assigned", "order-status-changed", "order-cancelled"})
    public void consumir(ConsumerRecord<String, byte[]> mensagem) {
        service.registrar(lerEvento(mensagem));
    }

    private EventoRastreamentoRequest lerEvento(ConsumerRecord<String, byte[]> mensagem) {
        if (mensagem.value() == null) {
            throw invalido("A mensagem precisa conter um objeto JSON.");
        }
        try {
            String json = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(mensagem.value())).toString();
            JsonNode corpo = mapper.readTree(json);
            if (corpo == null || !corpo.isObject()) {
                throw invalido("A mensagem precisa conter um objeto JSON.");
            }

            String tipo = texto(corpo, "eventType");
            if (!mensagem.topic().equals(tipo)) {
                throw invalido("O campo eventType deve corresponder ao tópico de origem.");
            }
            TipoEvento tipoEvento = switch (tipo) {
                case "order-created" -> TipoEvento.CRIACAO;
                case "order-assigned" -> TipoEvento.ATRIBUICAO;
                case "order-status-changed" -> TipoEvento.ALTERACAO_STATUS;
                case "order-cancelled" -> TipoEvento.CANCELAMENTO;
                default -> throw invalido("O tipo de evento não é aceito pelo rastreamento.");
            };
            UUID evento = uuid(corpo, "eventId");
            UUID pedido = uuid(corpo, "orderId");
            UUID cliente = uuid(corpo, "clientId");
            JsonNode campoEntregador = corpo.get("delivererId");
            UUID entregador = campoEntregador == null || campoEntregador.isNull() ? null : uuid(corpo, "delivererId");

            StatusPedido status;
            try {
                status = StatusPedido.valueOf(texto(corpo, "status"));
            } catch (IllegalArgumentException erro) {
                throw invalido("O campo status contém um valor desconhecido.");
            }
            validarTipo(tipoEvento, status, entregador);
            Instant ocorrencia = ocorrencia(corpo);
            return new EventoRastreamentoRequest(evento, pedido, cliente, entregador, tipoEvento, status, ocorrencia);
        } catch (IOException | tools.jackson.core.JacksonException erro) {
            throw invalido("A mensagem deve ser um JSON válido codificado em UTF-8.");
        }
    }

    private void validarTipo(TipoEvento tipo, StatusPedido status, UUID entregador) {
        if (tipo == TipoEvento.ATRIBUICAO && entregador == null) {
            throw invalido("O campo delivererId é obrigatório para uma atribuição confirmada.");
        }
        if ((tipo == TipoEvento.CRIACAO && status != StatusPedido.CRIADO)
                || (tipo == TipoEvento.CANCELAMENTO && status != StatusPedido.CANCELADO)) {
            throw invalido("O campo status é incompatível com o tipo de evento.");
        }
    }

    private String texto(JsonNode corpo, String campo) {
        JsonNode valor = corpo.get(campo);
        if (valor == null || !valor.isTextual() || valor.stringValue().isBlank()) {
            throw invalido("O campo " + campo + " deve conter um texto não vazio.");
        }
        return valor.stringValue();
    }

    private UUID uuid(JsonNode corpo, String campo) {
        String valor = texto(corpo, campo);
        try {
            UUID id = UUID.fromString(valor);
            if (id.toString().equalsIgnoreCase(valor)) {
                return id;
            }
        } catch (IllegalArgumentException erro) {
            throw invalido("O campo " + campo + " deve conter um UUID válido.");
        }
        throw invalido("O campo " + campo + " deve conter um UUID válido.");
    }

    private Instant ocorrencia(JsonNode corpo) {
        String valor = texto(corpo, "occurredAt");
        try {
            if (valor.endsWith("Z") || valor.endsWith("+00:00")) {
                Instant data = OffsetDateTime.parse(valor).toInstant();
                data.toEpochMilli();
                return data;
            }
        } catch (DateTimeParseException | ArithmeticException erro) {
            throw invalido("O campo occurredAt deve conter uma data ISO 8601 válida em UTC.");
        }
        throw invalido("O campo occurredAt deve conter uma data ISO 8601 válida em UTC.");
    }

    private EventoInvalidoException invalido(String mensagem) {
        return new EventoInvalidoException(mensagem);
    }
}
