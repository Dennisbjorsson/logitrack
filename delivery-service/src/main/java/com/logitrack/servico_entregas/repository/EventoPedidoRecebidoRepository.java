package com.logitrack.servico_entregas.repository;

import com.logitrack.servico_entregas.entity.EventoPedidoRecebido;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface EventoPedidoRecebidoRepository extends JpaRepository<EventoPedidoRecebido, UUID> {
    @Query("""
        select min(e.ocorridoEm) from EventoPedidoRecebido e
        where e.pedidoId = :pedidoId and e.tipo = :tipo and e.ocorridoEm >= :desde
        and ((:status is null and e.entregadorId = :entregadorId)
            or (e.status = :status and (e.entregadorId is null or e.entregadorId = :entregadorId)))
        """)
    Optional<Instant> buscarPrimeiraOcorrencia(UUID pedidoId, String tipo, UUID entregadorId,
                                               String status, Instant desde);
}
