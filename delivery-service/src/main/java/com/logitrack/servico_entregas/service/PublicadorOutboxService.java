package com.logitrack.servico_entregas.service;

import com.logitrack.servico_entregas.entity.EventoOutbox;
import com.logitrack.servico_entregas.entity.StatusEntrega;
import com.logitrack.servico_entregas.event.EntregaAtribuidaEvent;
import com.logitrack.servico_entregas.repository.EntregaRepository;
import com.logitrack.servico_entregas.repository.EventoOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.sqs.SqsClient;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
public class PublicadorOutboxService {
    private static final Logger LOG = LoggerFactory.getLogger(PublicadorOutboxService.class);
    private final EntregaRepository entregas;
    private final EventoOutboxRepository outbox;
    private final KafkaTemplate<String, String> kafka;
    private final SqsClient sqs;
    private final String fila;
    private final Clock relogio;

    public PublicadorOutboxService(EntregaRepository entregas, EventoOutboxRepository outbox,
                                   KafkaTemplate<String, String> kafka, SqsClient sqs,
                                   @Value("${logitrack.aws.queue-url}") String fila, Clock relogio) {
        this.entregas = entregas;
        this.outbox = outbox;
        this.kafka = kafka;
        this.sqs = sqs;
        this.fila = fila;
        this.relogio = relogio;
    }

    @Transactional
    public void publicar(UUID id, UUID pedidoId) {
        // A trava do pedido serializa publicações, atribuições e cancelamentos entre instâncias.
        var entrega = entregas.bloquearPorPedidoId(pedidoId).orElseThrow();
        var evento = outbox.findById(id).orElseThrow();
        if (!pedidoId.equals(evento.getPedidoId()) || evento.getFinalizadoEm() != null
                || evento.getProximaTentativa().isAfter(relogio.instant())) {
            return;
        }
        try {
            if (evento.getDestino() == EventoOutbox.Destino.KAFKA) {
                if (entrega.getStatus() != StatusEntrega.CANCELADA) {
                    kafka.send(EntregaAtribuidaEvent.TIPO, pedidoId.toString(), evento.getPayload())
                            .get(12, TimeUnit.SECONDS);
                }
            } else {
                sqs.sendMessage(req -> req.queueUrl(fila).messageBody(evento.getPayload()));
            }
            evento.finalizar(relogio.instant());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            reagendar(evento, ex);
        } catch (ExecutionException | TimeoutException | RuntimeException ex) {
            reagendar(evento, ex);
        }
    }

    private void reagendar(EventoOutbox evento, Exception ex) {
        evento.reagendar(relogio.instant());
        LOG.warn("Falha ao publicar o evento {} em {} ({}). Uma nova tentativa foi agendada.",
                evento.getId(), evento.getDestino(), ex.getClass().getSimpleName());
    }
}
