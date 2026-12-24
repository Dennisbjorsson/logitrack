package com.logitrack.servico_entregas.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
public class IntegracaoConfig {
    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }

    @Bean
    SqsClient sqsClient(@Value("${logitrack.aws.endpoint}") URI endpoint,
                        @Value("${logitrack.aws.region}") String regiao,
                        @Value("${logitrack.aws.queue-url}") URI fila,
                        @Value("${logitrack.aws.access-key-id}") String chave,
                        @Value("${logitrack.aws.secret-access-key}") String segredo) {
        validarSqsLocal(endpoint, fila);
        return SqsClient.builder().endpointOverride(endpoint).region(Region.of(regiao))
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(chave, segredo)))
                .httpClientBuilder(UrlConnectionHttpClient.builder()
                        .connectionTimeout(Duration.ofSeconds(2)).socketTimeout(Duration.ofSeconds(3)))
                .overrideConfiguration(config -> config.apiCallTimeout(Duration.ofSeconds(5))
                        .apiCallAttemptTimeout(Duration.ofSeconds(4)))
                .build();
    }

    static void validarSqsLocal(URI endpoint, URI fila) {
        if (!urlLocalValida(endpoint) || !urlLocalValida(fila)
                || !endpoint.getScheme().equalsIgnoreCase(fila.getScheme())
                || !endpoint.getHost().equalsIgnoreCase(fila.getHost())
                || porta(endpoint) != porta(fila)
                || !fila.getPath().endsWith("/delivery-notifications")) {
            throw new IllegalArgumentException("Configure o endpoint e a fila delivery-notifications na mesma origem do LocalStack.");
        }
    }

    private static boolean urlLocalValida(URI uri) {
        if (uri.getHost() == null || !Set.of("http", "https").contains(uri.getScheme())
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            return false;
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT).replaceFirst("\\.$", "");
        return !host.matches("(?:.*\\.)?(?:amazonaws\\.com(?:\\.cn)?|api\\.aws|c2s\\.ic\\.gov|sc2s\\.sgov\\.gov)");
    }

    private static int porta(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return uri.getScheme().equals("https") ? 443 : 80;
    }
}
