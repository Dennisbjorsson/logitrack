package com.logitrack.servico_pedidos.event;

import com.logitrack.servico_pedidos.entity.EventoOutbox;
import com.logitrack.servico_pedidos.repository.EventoOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class OutboxPublisher {
    private static final Logger LOG = LoggerFactory.getLogger(OutboxPublisher.class);

    private final EventoOutboxRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate transacao;
    private final Clock relogio;

    public OutboxPublisher(EventoOutboxRepository repository, KafkaTemplate<String, String> kafka,
                           TransactionTemplate transacao, Clock relogio) {
        this.repository = repository;
        this.kafka = kafka;
        this.transacao = transacao;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${logitrack.outbox.intervalo-ms:1000}")
    public void publicarPendentes() {
        for (Long id : repository.buscarPendentes(relogio.instant(), PageRequest.of(0, 20))) {
            transacao.executeWithoutResult(estado -> repository.bloquear(id)
                .filter(evento -> evento.pronto(relogio.instant()))
                .ifPresent(evento -> publicar(id, evento)));
            if (Thread.currentThread().isInterrupted()) {
                break;
            }
        }
    }

    private void publicar(Long id, EventoOutbox evento) {
        try {
            kafka.send(evento.getTopico(), evento.getPedidoId().toString(), evento.getConteudo())
                .get(17, TimeUnit.SECONDS);
            evento.confirmarPublicacao(relogio.instant());
        } catch (InterruptedException erro) {
            registrarFalha(id, evento, erro);
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException | RuntimeException erro) {
            registrarFalha(id, evento, erro);
        }
    }

    private void registrarFalha(Long id, EventoOutbox evento, Exception erro) {
        evento.registrarFalha(relogio.instant());
        LOG.warn("Falha ao publicar evento da Outbox {}. Tentativa {}.", id, evento.getTentativas(), erro);
    }
}
