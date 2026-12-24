package com.logitrack.servico_entregas.config;

import com.logitrack.servico_entregas.exception.EventoPedidoInvalidoException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class KafkaConfig {
    @Bean
    DefaultErrorHandler tratamentoKafka(KafkaTemplate<String, String> kafka) {
        var recuperador = new DeadLetterPublishingRecoverer(kafka,
                (registro, erro) -> new TopicPartition(registro.topic() + ".DLT", registro.partition()));
        recuperador.setFailIfSendResultIsError(true);
        recuperador.setWaitForSendResultTimeout(Duration.ofSeconds(12));
        var handler = new DefaultErrorHandler(recuperador,
                new FixedBackOff(5000, FixedBackOff.UNLIMITED_ATTEMPTS));
        handler.addNotRetryableExceptions(EventoPedidoInvalidoException.class);
        return handler;
    }
}
