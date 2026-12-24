package com.logitrack.servico_pedidos.repository;

import com.logitrack.servico_pedidos.entity.EventoRecebido;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EventoRecebidoRepository extends JpaRepository<EventoRecebido, UUID> {}
