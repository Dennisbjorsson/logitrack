package com.logitrack.servico_entregas.service;

import com.logitrack.servico_entregas.client.UsuarioClient;
import com.logitrack.servico_entregas.dto.EntregadorResponse;
import com.logitrack.servico_entregas.entity.StatusEntrega;
import com.logitrack.servico_entregas.exception.UsuarioServiceIndisponivelException;
import com.logitrack.servico_entregas.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.mockito.Mockito.*;

class ProcessamentoEntregaServiceTest {
    private final UUID pedido = UUID.randomUUID();
    private final Instant agora = Instant.parse("2026-12-23T15:30:00Z");
    private final EntregaRepository entregas = mock(EntregaRepository.class);
    private final EntregaService servico = mock(EntregaService.class);
    private final UsuarioClient usuarios = mock(UsuarioClient.class);
    private final ProcessamentoEntregaService processamento = new ProcessamentoEntregaService(entregas,
            mock(EventoOutboxRepository.class), servico, mock(PublicadorOutboxService.class), usuarios,
            Clock.fixed(agora, ZoneOffset.UTC));

    @BeforeEach
    void preparar() {
        when(entregas.buscarPedidosParaAtribuicao(eq(StatusEntrega.PENDENTE), eq(agora), any()))
                .thenReturn(List.of(pedido));
    }

    @Test
    void escolheMenorUuidTextualEntreEntregadoresAtivos() {
        var menor = UUID.fromString("10000000-0000-0000-0000-000000000000");
        var maior = UUID.fromString("f0000000-0000-0000-0000-000000000000");
        when(usuarios.consultarEntregadores()).thenReturn(List.of(
                new EntregadorResponse(maior, "Ana", "ana@example.com", "ENTREGADOR", true),
                new EntregadorResponse(new UUID(0, 0), "João", "joao@example.com", "ENTREGADOR", false),
                new EntregadorResponse(new UUID(0, 1), "Rita", "rita@example.com", "CLIENTE", true),
                new EntregadorResponse(menor, "Bia", "bia@example.com", "ENTREGADOR", true)));
        processamento.atribuirPendentes();
        verify(servico).tentarAtribuir(pedido, Optional.of(menor));
    }

    @Test
    void agendaNovaTentativaQuandoNaoExistemEntregadores() {
        when(usuarios.consultarEntregadores()).thenReturn(List.of());
        processamento.atribuirPendentes();
        verify(servico).tentarAtribuir(pedido, Optional.empty());
    }

    @Test
    void preservaPedidoDuranteFalhaETentaNovamenteAposRecuperacao() {
        UUID id = UUID.randomUUID();
        when(usuarios.consultarEntregadores()).thenThrow(new UsuarioServiceIndisponivelException())
                .thenReturn(List.of(new EntregadorResponse(id, "Ana", "ana@example.com", "ENTREGADOR", true)));
        processamento.atribuirPendentes();
        processamento.atribuirPendentes();
        var ordem = inOrder(servico);
        ordem.verify(servico).tentarAtribuir(pedido, Optional.empty());
        ordem.verify(servico).tentarAtribuir(pedido, Optional.of(id));
    }
}
