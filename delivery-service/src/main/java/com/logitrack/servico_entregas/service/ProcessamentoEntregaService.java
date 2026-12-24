package com.logitrack.servico_entregas.service;

import com.logitrack.servico_entregas.client.UsuarioClient;
import com.logitrack.servico_entregas.dto.EntregadorResponse;
import com.logitrack.servico_entregas.entity.StatusEntrega;
import com.logitrack.servico_entregas.exception.UsuarioServiceIndisponivelException;
import com.logitrack.servico_entregas.repository.EntregaRepository;
import com.logitrack.servico_entregas.repository.EventoOutboxRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.Clock;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

@Component
public class ProcessamentoEntregaService {
    private static final Logger LOG = LoggerFactory.getLogger(ProcessamentoEntregaService.class);
    private final EntregaRepository entregas;
    private final EventoOutboxRepository outbox;
    private final EntregaService servico;
    private final PublicadorOutboxService publicador;
    private final UsuarioClient usuarios;
    private final Clock relogio;

    public ProcessamentoEntregaService(EntregaRepository entregas, EventoOutboxRepository outbox,
                                       EntregaService servico, PublicadorOutboxService publicador,
                                       UsuarioClient usuarios, Clock relogio) {
        this.entregas = entregas;
        this.outbox = outbox;
        this.servico = servico;
        this.publicador = publicador;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    @Scheduled(fixedDelayString = "${logitrack.atribuicao.intervalo-ms}")
    public void atribuirPendentes() {
        var pedidos = entregas.buscarPedidosParaAtribuicao(StatusEntrega.PENDENTE, relogio.instant(),
                PageRequest.of(0, 50));
        if (pedidos.isEmpty()) {
            return;
        }
        Optional<UUID> entregador = selecionarEntregador();
        for (UUID pedidoId : pedidos) {
            try {
                servico.tentarAtribuir(pedidoId, entregador);
            } catch (RuntimeException ex) {
                LOG.warn("Falha ao processar a atribuição do pedido {}.", pedidoId, ex);
            }
        }
    }

    private Optional<UUID> selecionarEntregador() {
        try {
            return usuarios.consultarEntregadores().stream()
                    .filter(entregador -> entregador.active() && "ENTREGADOR".equals(entregador.role()))
                    .map(EntregadorResponse::id)
                    .min(Comparator.comparing(UUID::toString));
        } catch (UsuarioServiceIndisponivelException ex) {
            LOG.warn("Serviço de usuários indisponível. As atribuições serão tentadas novamente.");
            return Optional.empty();
        }
    }

    @Scheduled(fixedDelayString = "${logitrack.outbox.intervalo-ms}")
    public void publicarPendentes() {
        var eventos = outbox.buscarPendentes(relogio.instant(), PageRequest.of(0, 20));
        for (var evento : eventos) {
            try {
                publicador.publicar(evento.getId(), evento.getPedidoId());
            } catch (RuntimeException ex) {
                LOG.warn("Falha ao processar o registro de Outbox {}.", evento.getId(), ex);
            }
        }
    }
}
