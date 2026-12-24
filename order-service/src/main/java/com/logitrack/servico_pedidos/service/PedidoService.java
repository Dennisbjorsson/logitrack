package com.logitrack.servico_pedidos.service;

import com.logitrack.servico_pedidos.dto.CriarPedidoRequest;
import com.logitrack.servico_pedidos.dto.PedidoResponse;
import com.logitrack.servico_pedidos.entity.EventoRecebido;
import com.logitrack.servico_pedidos.entity.Pedido;
import com.logitrack.servico_pedidos.entity.StatusPedido;
import com.logitrack.servico_pedidos.event.EntregaAtribuidaEvent;
import com.logitrack.servico_pedidos.event.OutboxService;
import com.logitrack.servico_pedidos.event.TipoEventoPedido;
import com.logitrack.servico_pedidos.exception.ConflitoPedidoException;
import com.logitrack.servico_pedidos.exception.PedidoNaoEncontradoException;
import com.logitrack.servico_pedidos.repository.EventoRecebidoRepository;
import com.logitrack.servico_pedidos.repository.PedidoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class PedidoService {
    private static final Logger LOG = LoggerFactory.getLogger(PedidoService.class);

    private final PedidoRepository pedidos;
    private final EventoRecebidoRepository recebidos;
    private final OutboxService outbox;

    public PedidoService(PedidoRepository pedidos, EventoRecebidoRepository recebidos, OutboxService outbox) {
        this.pedidos = pedidos;
        this.recebidos = recebidos;
        this.outbox = outbox;
    }

    public PedidoResponse criar(CriarPedidoRequest request, JwtAuthenticationToken usuario) {
        exigir(possuiRole(usuario, "CLIENTE"));
        Pedido pedido = pedidos.saveAndFlush(new Pedido(sujeito(usuario), request.description(),
            request.pickupAddress(), request.deliveryAddress()));
        outbox.registrar(pedido, TipoEventoPedido.CRIADO);
        return PedidoResponse.de(pedido);
    }

    @Transactional(readOnly = true)
    public List<PedidoResponse> listar(JwtAuthenticationToken usuario) {
        UUID pessoa = sujeito(usuario);
        boolean cliente = possuiRole(usuario, "CLIENTE");
        boolean entregador = possuiRole(usuario, "ENTREGADOR");
        List<Pedido> resultado;
        if (possuiRole(usuario, "ADMIN")) {
            resultado = pedidos.findAll();
        } else if (cliente && entregador) {
            resultado = pedidos.findByClienteIdOrEntregadorId(pessoa, pessoa);
        } else if (cliente) {
            resultado = pedidos.findByClienteId(pessoa);
        } else if (entregador) {
            resultado = pedidos.findByEntregadorId(pessoa);
        } else {
            throw acessoNegado();
        }
        return resultado.stream().map(PedidoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public PedidoResponse consultar(UUID id, JwtAuthenticationToken usuario) {
        Pedido pedido = pedidos.findById(id).orElseThrow(PedidoNaoEncontradoException::new);
        UUID pessoa = sujeito(usuario);
        exigir(possuiRole(usuario, "ADMIN")
            || possuiRole(usuario, "CLIENTE") && pessoa.equals(pedido.getClienteId())
            || possuiRole(usuario, "ENTREGADOR") && pessoa.equals(pedido.getEntregadorId()));
        return PedidoResponse.de(pedido);
    }

    public PedidoResponse atualizarStatus(UUID id, StatusPedido destino, JwtAuthenticationToken usuario) {
        boolean admin = possuiRole(usuario, "ADMIN");
        exigir(admin || destino != StatusPedido.CANCELADO && possuiRole(usuario, "ENTREGADOR"));
        Pedido pedido = buscarParaAlteracao(id);
        exigir(admin || sujeito(usuario).equals(pedido.getEntregadorId()));
        return alterarStatus(pedido, destino);
    }

    public void cancelar(UUID id, JwtAuthenticationToken usuario) {
        boolean admin = possuiRole(usuario, "ADMIN");
        exigir(admin || possuiRole(usuario, "CLIENTE"));
        Pedido pedido = buscarParaAlteracao(id);
        exigir(admin || sujeito(usuario).equals(pedido.getClienteId()));
        alterarStatus(pedido, StatusPedido.CANCELADO);
    }

    public void receberAtribuicao(EntregaAtribuidaEvent evento) {
        var pedidoEncontrado = pedidos.buscarParaAlteracao(evento.orderId());
        if (recebidos.existsById(evento.eventId())) {
            return;
        }
        recebidos.saveAndFlush(new EventoRecebido(evento.eventId()));
        if (pedidoEncontrado.isEmpty()) {
            LOG.warn("Atribuição {} recusada. Pedido {} não encontrado.", evento.eventId(), evento.orderId());
            return;
        }
        Pedido pedido = pedidoEncontrado.get();
        boolean alterado;
        try {
            alterado = pedido.atribuirEntregador(evento.delivererId());
        } catch (ConflitoPedidoException erro) {
            LOG.warn("Atribuição {} recusada para o pedido {}. {}", evento.eventId(), evento.orderId(),
                erro.getMessage());
            return;
        }
        if (alterado) {
            outbox.registrar(pedido, TipoEventoPedido.ATRIBUIDO);
        }
    }

    private PedidoResponse alterarStatus(Pedido pedido, StatusPedido destino) {
        pedido.alterarStatus(destino);
        pedidos.flush();
        outbox.registrar(pedido, destino == StatusPedido.CANCELADO
            ? TipoEventoPedido.CANCELADO : TipoEventoPedido.STATUS_ALTERADO);
        return PedidoResponse.de(pedido);
    }

    private Pedido buscarParaAlteracao(UUID id) {
        return pedidos.buscarParaAlteracao(id).orElseThrow(PedidoNaoEncontradoException::new);
    }

    private static boolean possuiRole(JwtAuthenticationToken usuario, String role) {
        return usuario != null && usuario.isAuthenticated()
            && usuario.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + role));
    }

    private static UUID sujeito(JwtAuthenticationToken usuario) {
        exigir(usuario != null && usuario.isAuthenticated());
        return UUID.fromString(usuario.getToken().getSubject());
    }

    private static void exigir(boolean autorizado) {
        if (!autorizado) {
            throw acessoNegado();
        }
    }

    private static AccessDeniedException acessoNegado() {
        return new AccessDeniedException("Acesso não autorizado.");
    }
}
