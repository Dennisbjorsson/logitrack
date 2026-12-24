package com.logitrack.servico_rastreamento.service;

import static com.logitrack.servico_rastreamento.entity.StatusPedido.*;
import static com.logitrack.servico_rastreamento.event.TipoEvento.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.logitrack.servico_rastreamento.dto.EventoRastreamentoRequest;
import com.logitrack.servico_rastreamento.entity.EventoRastreamento;
import com.logitrack.servico_rastreamento.entity.StatusPedido;
import com.logitrack.servico_rastreamento.event.TipoEvento;
import com.logitrack.servico_rastreamento.exception.EventoConflitanteException;
import com.logitrack.servico_rastreamento.exception.HistoricoInconsistenteException;
import com.logitrack.servico_rastreamento.exception.HistoricoNaoEncontradoException;
import com.logitrack.servico_rastreamento.repository.EventoRastreamentoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class RastreamentoServiceTest {
    private static final UUID PEDIDO = UUID.randomUUID();
    private static final UUID CLIENTE = UUID.randomUUID();
    private static final UUID ENTREGADOR = UUID.randomUUID();
    private static final Instant INICIO = Instant.parse("2026-12-23T15:30:00.123456789Z");
    private static final EventoRastreamentoRequest CRIACAO_EVENTO =
            evento(CRIACAO, CRIADO, CLIENTE, null, INICIO);
    private static final EventoRastreamentoRequest ATRIBUICAO_EVENTO =
            evento(ATRIBUICAO, CRIADO, CLIENTE, ENTREGADOR, INICIO.plusNanos(1));

    @Mock
    EventoRastreamentoRepository repository;

    @AfterEach
    void limparAutenticacao() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void registraPorInsercaoPreservandoOcorrencia() {
        service().registrar(CRIACAO_EVENTO);

        var captor = ArgumentCaptor.forClass(EventoRastreamento.class);
        verify(repository).insert(captor.capture());
        assertEquals(CRIACAO_EVENTO.eventId(), captor.getValue().eventoId());
        assertEquals(INICIO, captor.getValue().ocorrencia());
        assertNotNull(captor.getValue().dataRegistro());
    }

    @Test
    void confirmaDuplicataIdenticaSemAlterarRegistroOriginal() {
        simularDuplicata(CRIACAO_EVENTO);
        assertDoesNotThrow(() -> service().registrar(CRIACAO_EVENTO));
        verify(repository).insert(any(EventoRastreamento.class));
        verify(repository).findById(CRIACAO_EVENTO.eventId());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void rejeitaReutilizacaoDoIdentificadorComOcorrenciaDiferente() {
        simularDuplicata(CRIACAO_EVENTO);
        var conflito = new EventoRastreamentoRequest(CRIACAO_EVENTO.eventId(), PEDIDO, CLIENTE, null,
                CRIACAO, CRIADO, INICIO.plusNanos(1));

        assertThrows(EventoConflitanteException.class, () -> service().registrar(conflito));
        verify(repository).insert(any(EventoRastreamento.class));
        verify(repository).findById(CRIACAO_EVENTO.eventId());
        verifyNoMoreInteractions(repository);
    }

    @Test
    void propagaFalhaDePersistenciaParaPermitirNovaTentativa() {
        var falha = new DataAccessResourceFailureException("MongoDB indisponível.");
        when(repository.insert(any(EventoRastreamento.class))).thenThrow(falha);

        assertSame(falha, assertThrows(DataAccessResourceFailureException.class,
                () -> service().registrar(CRIACAO_EVENTO)));
    }

    @Test
    void aceitaChegadaForaDeOrdemEUsaOrdenacaoCronologicaDoRepositorio() {
        var service = service();
        service.registrar(ATRIBUICAO_EVENTO);
        service.registrar(CRIACAO_EVENTO);
        var insercoes = ArgumentCaptor.forClass(EventoRastreamento.class);
        verify(repository, times(2)).insert(insercoes.capture());
        assertEquals(List.of(ATRIBUICAO_EVENTO.eventId(), CRIACAO_EVENTO.eventId()),
                insercoes.getAllValues().stream().map(EventoRastreamento::eventoId).toList());
        autenticar(UUID.randomUUID(), "ROLE_ADMIN");
        historico(CRIACAO_EVENTO, ATRIBUICAO_EVENTO);

        assertEquals(List.of(INICIO, INICIO.plusNanos(1)),
                service.consultarHistorico(PEDIDO).stream().map(resposta -> resposta.occurredAt()).toList());
    }

    @Test
    void retornaHistoricoInexistenteEnquantoCriacaoNaoChegar() {
        autenticar(UUID.randomUUID(), "ROLE_ADMIN");
        historico(ATRIBUICAO_EVENTO);

        assertThrows(HistoricoNaoEncontradoException.class, () -> service().consultarHistorico(PEDIDO));
    }

    @Test
    void permiteConsultaPeloProprietarioEExcluiEventoComClienteDivergente() {
        autenticar(CLIENTE, "ROLE_CLIENTE");
        historico(CRIACAO_EVENTO, evento(ATRIBUICAO, CRIADO, UUID.randomUUID(), ENTREGADOR, INICIO.plusSeconds(1)));

        assertEquals(1, service().consultarHistorico(PEDIDO).size());
    }

    @ParameterizedTest
    @EnumSource(value = StatusPedido.class, names = {"ENTREGUE", "CANCELADO"})
    void preservaAcessoDoEntregadorConfirmadoAposEncerramento(StatusPedido status) {
        autenticar(ENTREGADOR, "ROLE_ENTREGADOR");
        TipoEvento tipo = status == CANCELADO ? CANCELAMENTO : ALTERACAO_STATUS;
        historico(CRIACAO_EVENTO, ATRIBUICAO_EVENTO, evento(tipo, status, CLIENTE, null, INICIO.plusSeconds(1)));

        assertEquals(3, service().consultarHistorico(PEDIDO).size());
    }

    @Test
    void bloqueiaClienteQueNaoEProprietario() {
        autenticar(UUID.randomUUID(), "ROLE_CLIENTE");
        historico(CRIACAO_EVENTO);

        assertThrows(AccessDeniedException.class, () -> service().consultarHistorico(PEDIDO));
    }

    @Test
    void bloqueiaEntregadorCitadoEmStatusOuConfirmadoComClienteDivergente() {
        autenticar(ENTREGADOR, "ROLE_ENTREGADOR");
        historico(CRIACAO_EVENTO,
                evento(ATRIBUICAO, CRIADO, UUID.randomUUID(), ENTREGADOR, INICIO.plusNanos(1)),
                evento(ALTERACAO_STATUS, EM_ROTA, CLIENTE, ENTREGADOR, INICIO.plusSeconds(1)));

        assertThrows(AccessDeniedException.class, () -> service().consultarHistorico(PEDIDO));
    }

    @Test
    void bloqueiaEntregadorQuandoHaAtribuicoesDivergentes() {
        autenticar(ENTREGADOR, "ROLE_ENTREGADOR");
        historico(CRIACAO_EVENTO, ATRIBUICAO_EVENTO,
                evento(ATRIBUICAO, CRIADO, CLIENTE, UUID.randomUUID(), INICIO.plusSeconds(1)));

        assertThrows(AccessDeniedException.class, () -> service().consultarHistorico(PEDIDO));
    }

    @Test
    void informaAoAdministradorQuandoHaProprietariosDivergentes() {
        autenticar(UUID.randomUUID(), "ROLE_ADMIN");
        historico(CRIACAO_EVENTO, evento(CRIACAO, CRIADO, UUID.randomUUID(), null, INICIO.plusSeconds(1)));

        assertThrows(HistoricoInconsistenteException.class, () -> service().consultarHistorico(PEDIDO));
    }

    @Test
    void bloqueiaChamadaAoServiceSemAutenticacao() {
        assertThrows(AccessDeniedException.class, () -> service().consultarHistorico(PEDIDO));
        verifyNoInteractions(repository);
    }

    private RastreamentoService service() {
        return new RastreamentoService(repository);
    }

    private void simularDuplicata(EventoRastreamentoRequest evento) {
        when(repository.insert(any(EventoRastreamento.class))).thenThrow(new DuplicateKeyException("Evento existente."));
        when(repository.findById(evento.eventId())).thenReturn(Optional.of(documento(evento)));
    }

    private void historico(EventoRastreamentoRequest... eventos) {
        when(repository.findByPedidoIdOrderByDataOcorrenciaAscNanosSubmilissegundoAscEventoIdAsc(PEDIDO))
                .thenReturn(java.util.Arrays.stream(eventos).map(RastreamentoServiceTest::documento).toList());
    }

    private static EventoRastreamento documento(EventoRastreamentoRequest evento) {
        return EventoRastreamento.registrar(evento, INICIO.plusSeconds(10));
    }

    private static EventoRastreamentoRequest evento(TipoEvento tipo, StatusPedido status, UUID cliente,
                                                     UUID entregador, Instant ocorrencia) {
        return new EventoRastreamentoRequest(UUID.randomUUID(), PEDIDO, cliente, entregador, tipo, status, ocorrencia);
    }

    private void autenticar(UUID usuario, String role) {
        Jwt jwt = Jwt.withTokenValue("token-de-teste").header("alg", "RS256").subject(usuario.toString()).build();
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority(role))));
    }
}
