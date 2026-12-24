package com.logitrack.servico_rastreamento.config;

import com.logitrack.servico_rastreamento.exception.EventoConflitanteException;
import com.logitrack.servico_rastreamento.exception.EventoInvalidoException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
public class KafkaConfig {
    @Bean
    DefaultErrorHandler rastreamentoErrorHandler(KafkaTemplate<Object, Object> template) {
        // O produtor escolhe a partição da DLT. Ela pode ter menos partições que o tópico original.
        var recuperador = new DeadLetterPublishingRecoverer(template,
                (registro, erro) -> new TopicPartition(registro.topic() + ".tracking.DLT", -1));
        recuperador.setFailIfSendResultIsError(true);

        var handler = new DefaultErrorHandler(recuperador, new FixedBackOff(5_000, FixedBackOff.UNLIMITED_ATTEMPTS));
        handler.addNotRetryableExceptions(EventoInvalidoException.class, EventoConflitanteException.class);
        return handler;
    }
}
