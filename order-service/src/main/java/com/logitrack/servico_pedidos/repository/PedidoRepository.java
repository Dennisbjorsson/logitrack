package com.logitrack.servico_pedidos.repository;

import com.logitrack.servico_pedidos.entity.Pedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PedidoRepository extends JpaRepository<Pedido, UUID> {
    List<Pedido> findByClienteId(UUID clienteId);
    List<Pedido> findByEntregadorId(UUID entregadorId);
    List<Pedido> findByClienteIdOrEntregadorId(UUID clienteId, UUID entregadorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> buscarParaAlteracao(@Param("id") UUID id);
}
