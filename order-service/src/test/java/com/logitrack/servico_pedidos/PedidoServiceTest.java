package com.logitrack.servico_pedidos;

import com.logitrack.servico_pedidos.dto.CriarPedidoRequest;
import com.logitrack.servico_pedidos.entity.Pedido;
import com.logitrack.servico_pedidos.entity.StatusPedido;
import com.logitrack.servico_pedidos.event.EntregaAtribuidaEvent;
import com.logitrack.servico_pedidos.event.OutboxService;
import com.logitrack.servico_pedidos.event.TipoEventoPedido;
import com.logitrack.servico_pedidos.exception.ConflitoPedidoException;
import com.logitrack.servico_pedidos.exception.PedidoNaoEncontradoException;
import com.logitrack.servico_pedidos.repository.EventoRecebidoRepository;
import com.logitrack.servico_pedidos.repository.PedidoRepository;
import com.logitrack.servico_pedidos.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static com.logitrack.servico_pedidos.entity.StatusPedido.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PedidoServiceTest {
    private final UUID id = UUID.randomUUID();
    private final UUID cliente = UUID.randomUUID();
    private final UUID entregador = UUID.randomUUID();
    private final UUID terceiro = UUID.randomUUID();
    private final Pedido pedido = new Pedido(cliente, "Livros", "Rua A", "Rua B");

    @Mock PedidoRepository pedidos;
    @Mock EventoRecebidoRepository recebidos;
    @Mock OutboxService outbox;
    @InjectMocks PedidoService service;

    @Test
    void criaPedidoComClienteDoSubjectERegistraEvento() {
        when(pedidos.saveAndFlush(any(Pedido.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        var resposta = service.criar(new CriarPedidoRequest("Livros", "Rua A", "Rua B"), usuario(cliente, "CLIENTE"));
        assertEquals(cliente, resposta.clientId());
        assertEquals("Livros", resposta.description());
        assertEquals(CRIADO, resposta.status());
        assertNull(resposta.delivererId());
        verify(outbox).registrar(any(Pedido.class), eq(TipoEventoPedido.CRIADO));
    }

    @Test
    void recusaCriacaoPorAdministradorSemRoleDeCliente() {
        assertThrows(AccessDeniedException.class, () -> service.criar(
            new CriarPedidoRequest("Livros", "Rua A", "Rua B"), usuario(terceiro, "ADMIN")));
        verifyNoInteractions(pedidos, outbox);
    }

    @Test
    void listaPedidosPorRole() {
        when(pedidos.findByClienteId(cliente)).thenReturn(List.of(pedido));
        when(pedidos.findByEntregadorId(entregador)).thenReturn(List.of());
        when(pedidos.findAll()).thenReturn(List.of(pedido));
        assertEquals(1, service.listar(usuario(cliente, "CLIENTE")).size());
        assertTrue(service.listar(usuario(entregador, "ENTREGADOR")).isEmpty());
        assertEquals(1, service.listar(usuario(terceiro, "ADMIN")).size());
        verify(pedidos).findByClienteId(cliente);
        verify(pedidos).findByEntregadorId(entregador);
        verify(pedidos).findAll();
    }

    @Test
    void combinaAcessoDeClienteEEntregador() {
        service.listar(usuario(cliente, "CLIENTE", "ENTREGADOR"));
        verify(pedidos).findByClienteIdOrEntregadorId(cliente, cliente);
    }

    @Test
    void verificaPropriedadeNaConsultaPorId() {
        pedido.atribuirEntregador(entregador);
        when(pedidos.findById(id)).thenReturn(Optional.of(pedido));
        assertEquals(cliente, service.consultar(id, usuario(cliente, "CLIENTE")).clientId());
        assertEquals(entregador, service.consultar(id, usuario(entregador, "ENTREGADOR")).delivererId());
        assertEquals(CRIADO, service.consultar(id, usuario(terceiro, "ADMIN")).status());
        assertThrows(AccessDeniedException.class, () -> service.consultar(id, usuario(terceiro, "CLIENTE")));
        assertThrows(AccessDeniedException.class, () -> service.consultar(id, usuario(terceiro, "ENTREGADOR")));
    }

    @Test
    void distinguePedidoInexistente() {
        assertThrows(PedidoNaoEncontradoException.class, () -> service.consultar(id, usuario(cliente, "CLIENTE")));
    }

    @Test
    void permiteFluxoDeEntregaAoEntregadorAtribuidoEAdmin() {
        pedido.atribuirEntregador(entregador);
        bloquearPedido();
        assertEquals(COLETADO, service.atualizarStatus(id, COLETADO, usuario(entregador, "ENTREGADOR")).status());
        assertEquals(EM_ROTA, service.atualizarStatus(id, EM_ROTA, usuario(terceiro, "ADMIN")).status());
        assertEquals(ENTREGUE, service.atualizarStatus(id, ENTREGUE, usuario(entregador, "ENTREGADOR")).status());
        verify(outbox, times(3)).registrar(pedido, TipoEventoPedido.STATUS_ALTERADO);
    }

    @ParameterizedTest
    @EnumSource(value = StatusPedido.class, names = {"CRIADO", "EM_ROTA", "ENTREGUE"})
    void recusaTransicaoInvalidaAPartirDeCriado(StatusPedido destino) {
        bloquearPedido();
        assertThrows(ConflitoPedidoException.class,
            () -> service.atualizarStatus(id, destino, usuario(terceiro, "ADMIN")));
        verifyNoInteractions(outbox);
    }

    @Test
    void exigeEntregadorAntesDaColeta() {
        bloquearPedido();
        assertThrows(ConflitoPedidoException.class,
            () -> service.atualizarStatus(id, COLETADO, usuario(terceiro, "ADMIN")));
        assertEquals(CRIADO, pedido.getStatus());
        verifyNoInteractions(outbox);
    }

    @Test
    void impedeAlteracaoDePedidoEntregue() {
        pedido.atribuirEntregador(entregador);
        pedido.alterarStatus(COLETADO);
        pedido.alterarStatus(EM_ROTA);
        pedido.alterarStatus(ENTREGUE);
        bloquearPedido();
        assertThrows(ConflitoPedidoException.class, () -> service.cancelar(id, usuario(terceiro, "ADMIN")));
        verifyNoInteractions(outbox);
    }

    @Test
    void impedeAlteracaoPorClienteOuEntregadorNaoAtribuido() {
        bloquearPedido();
        assertThrows(AccessDeniedException.class,
            () -> service.atualizarStatus(id, COLETADO, usuario(cliente, "CLIENTE")));
        assertThrows(AccessDeniedException.class,
            () -> service.atualizarStatus(id, COLETADO, usuario(terceiro, "ENTREGADOR")));
        verifyNoInteractions(outbox);
    }

    @Test
    void clienteCancelaLogicamenteSeuPedidoUmaVez() {
        bloquearPedido();
        service.cancelar(id, usuario(cliente, "CLIENTE"));
        assertEquals(CANCELADO, pedido.getStatus());
        assertThrows(ConflitoPedidoException.class, () -> service.cancelar(id, usuario(cliente, "CLIENTE")));
        verify(outbox).registrar(pedido, TipoEventoPedido.CANCELADO);
        verify(pedidos, never()).deleteById(any());
    }

    @Test
    void adminCancelaPeloStatus() {
        bloquearPedido();
        assertEquals(CANCELADO, service.atualizarStatus(id, CANCELADO, usuario(terceiro, "ADMIN")).status());
        verify(outbox).registrar(pedido, TipoEventoPedido.CANCELADO);
    }

    @Test
    void recusaCancelamentoPorOutroClienteOuEntregador() {
        pedido.atribuirEntregador(entregador);
        bloquearPedido();
        assertThrows(AccessDeniedException.class, () -> service.cancelar(id, usuario(terceiro, "CLIENTE")));
        assertThrows(AccessDeniedException.class, () -> service.cancelar(id, usuario(entregador, "ENTREGADOR")));
        assertThrows(AccessDeniedException.class,
            () -> service.atualizarStatus(id, CANCELADO, usuario(entregador, "ENTREGADOR")));
        verifyNoInteractions(outbox);
    }

    @Test
    void recusaCancelamentoAposColeta() {
        pedido.atribuirEntregador(entregador);
        pedido.alterarStatus(COLETADO);
        bloquearPedido();
        assertThrows(ConflitoPedidoException.class, () -> service.cancelar(id, usuario(cliente, "CLIENTE")));
        verifyNoInteractions(outbox);
    }

    @Test
    void aceitaAtribuicaoEIgnoraReentregaDoMesmoEvento() {
        bloquearPedido();
        var evento = atribuicao(entregador);
        when(recebidos.existsById(evento.eventId())).thenReturn(false, true);
        service.receberAtribuicao(evento);
        service.receberAtribuicao(evento);
        assertEquals(entregador, pedido.getEntregadorId());
        verify(recebidos).saveAndFlush(any());
        verify(outbox).registrar(pedido, TipoEventoPedido.ATRIBUIDO);
    }

    @Test
    void preservaEntregadorEIgnoraAtribuicoesRedundantes() {
        pedido.atribuirEntregador(entregador);
        bloquearPedido();
        service.receberAtribuicao(atribuicao(terceiro));
        service.receberAtribuicao(atribuicao(entregador));
        assertEquals(entregador, pedido.getEntregadorId());
        verify(recebidos, times(2)).saveAndFlush(any());
        verifyNoInteractions(outbox);
    }

    @Test
    void recusaAtribuicaoEmPedidoCancelado() {
        pedido.alterarStatus(CANCELADO);
        bloquearPedido();
        service.receberAtribuicao(atribuicao(entregador));
        assertNull(pedido.getEntregadorId());
        verifyNoInteractions(outbox);
    }

    @Test
    void registraAtribuicaoRecusadaQuandoPedidoNaoExiste() {
        service.receberAtribuicao(atribuicao(entregador));
        verify(recebidos).saveAndFlush(any());
        verifyNoInteractions(outbox);
    }

    private void bloquearPedido() {
        when(pedidos.buscarParaAlteracao(id)).thenReturn(Optional.of(pedido));
    }

    private EntregaAtribuidaEvent atribuicao(UUID pessoa) {
        return new EntregaAtribuidaEvent(UUID.randomUUID(), "delivery-assigned", id, pessoa, Instant.now());
    }

    private JwtAuthenticationToken usuario(UUID pessoa, String... roles) {
        Jwt jwt = Jwt.withTokenValue("token-de-teste").header("alg", "RS256").subject(pessoa.toString()).build();
        return new JwtAuthenticationToken(jwt, Arrays.stream(roles)
            .map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList());
    }
}
