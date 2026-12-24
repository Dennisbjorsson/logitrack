package com.logitrack.servico_pedidos.repository;

import com.logitrack.servico_pedidos.entity.EventoOutbox;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface EventoOutboxRepository extends JpaRepository<EventoOutbox, Long> {
    @Query("""
        select e.id from EventoOutbox e
        where e.publicadoEm is null and e.proximaTentativa <= :agora
            and not exists (select anterior.id from EventoOutbox anterior
                where anterior.pedidoId = e.pedidoId and anterior.id < e.id and anterior.publicadoEm is null)
        order by e.id
        """)
    List<Long> buscarPendentes(@Param("agora") Instant agora, Pageable pagina);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EventoOutbox e where e.id = :id")
    Optional<EventoOutbox> bloquear(@Param("id") Long id);
}
