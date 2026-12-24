package com.logitrack.servico_rastreamento.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.logitrack.servico_rastreamento.entity.EventoRastreamento;
import org.springframework.data.repository.Repository;

public interface EventoRastreamentoRepository extends Repository<EventoRastreamento, UUID> {
    <S extends EventoRastreamento> S insert(S evento);

    Optional<EventoRastreamento> findById(UUID eventoId);

    List<EventoRastreamento> findByPedidoIdOrderByDataOcorrenciaAscNanosSubmilissegundoAscEventoIdAsc(UUID pedidoId);
}
