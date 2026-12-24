package com.logitrack.servico_entregas.repository;

import com.logitrack.servico_entregas.entity.EventoOutbox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface EventoOutboxRepository extends JpaRepository<EventoOutbox, UUID> {
    interface Referencia {
        UUID getId();
        UUID getPedidoId();
    }

    @Query("""
        select e.id as id, e.pedidoId as pedidoId from EventoOutbox e
        where e.finalizadoEm is null and e.proximaTentativa <= :agora
        order by e.proximaTentativa, e.id
        """)
    List<Referencia> buscarPendentes(Instant agora, Pageable pagina);
}
