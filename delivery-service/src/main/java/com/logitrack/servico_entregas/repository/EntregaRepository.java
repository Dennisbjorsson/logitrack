package com.logitrack.servico_entregas.repository;

import com.logitrack.servico_entregas.entity.Entrega;
import com.logitrack.servico_entregas.entity.StatusEntrega;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EntregaRepository extends JpaRepository<Entrega, UUID> {
    @Modifying
    @Query(value = """
        INSERT INTO entregas (id, pedido_id, cliente_id, status, data_criacao, data_atualizacao, versao)
        VALUES (UUID_TO_BIN(:id), UUID_TO_BIN(:pedidoId), UUID_TO_BIN(:clienteId), 'PENDENTE', :agora, :agora, 0)
        ON DUPLICATE KEY UPDATE pedido_id = pedido_id
        """, nativeQuery = true)
    void prepararPedido(String id, String pedidoId, String clienteId, Instant agora);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Entrega e where e.pedidoId = :pedidoId")
    Optional<Entrega> bloquearPorPedidoId(UUID pedidoId);

    Optional<Entrega> findByPedidoIdAndPedidoCriadoEmIsNotNull(UUID pedidoId);
    List<Entrega> findByPedidoCriadoEmIsNotNullOrderByDataCriacaoDescIdAsc();
    List<Entrega> findByClienteIdAndPedidoCriadoEmIsNotNullOrderByDataCriacaoDescIdAsc(UUID clienteId);
    List<Entrega> findByEntregadorIdAndConfirmadaEmIsNotNullOrderByDataCriacaoDescIdAsc(UUID entregadorId);

    @Query("""
        select e.pedidoId from Entrega e where e.status = :status and e.proximaTentativa <= :agora
        order by e.proximaTentativa, e.id
        """)
    List<UUID> buscarPedidosParaAtribuicao(StatusEntrega status, Instant agora, Pageable pagina);
}
