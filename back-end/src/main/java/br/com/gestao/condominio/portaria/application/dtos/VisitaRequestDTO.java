package br.com.gestao.condominio.portaria.application.dtos;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record VisitaRequestDTO(
    @NotNull(message = "A Unidade Habitacional é obrigatória")
    UUID idUnidadeDestino,

    @NotNull(message = "O Visitante é obrigatório")
    UUID idVisitante
) {
}
