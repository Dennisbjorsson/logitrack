package com.logitrack.servico_rastreamento.entity;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.logitrack.servico_rastreamento.dto.EventoRastreamentoRequest;
import com.logitrack.servico_rastreamento.event.TipoEvento;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Document("tracking_events")
@CompoundIndex(name = "pedido_ocorrencia_evento", def = "{'pedidoId': 1, 'dataOcorrencia': 1, 'nanosSubmilissegundo': 1, '_id': 1}")
public record EventoRastreamento(
        @Id UUID eventoId,
        UUID pedidoId,
        UUID clienteId,
        UUID entregadorId,
        TipoEvento tipoEvento,
        StatusPedido status,
        Instant dataOcorrencia,
        int nanosSubmilissegundo,
        Instant dataRegistro
) {
    public static EventoRastreamento registrar(EventoRastreamentoRequest evento, Instant dataRegistro) {
        Instant ocorrencia = evento.occurredAt();
        // O BSON armazena datas com precisão de milissegundos.
        return new EventoRastreamento(evento.eventId(), evento.orderId(), evento.clientId(),
                evento.delivererId(), evento.eventType(), evento.status(),
                ocorrencia.truncatedTo(ChronoUnit.MILLIS), ocorrencia.getNano() % 1_000_000,
                dataRegistro);
    }

    public Instant ocorrencia() {
        return dataOcorrencia.plusNanos(nanosSubmilissegundo);
    }
}
