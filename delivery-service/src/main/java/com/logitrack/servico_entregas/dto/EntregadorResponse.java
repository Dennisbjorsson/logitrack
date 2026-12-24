package com.logitrack.servico_entregas.dto;

import java.util.UUID;

public record EntregadorResponse(UUID id, String name, String email, String role, boolean active) {}
