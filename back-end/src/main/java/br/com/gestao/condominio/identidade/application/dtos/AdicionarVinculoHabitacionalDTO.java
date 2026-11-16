package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AdicionarVinculoHabitacionalDTO(
        @NotNull(message = "O id do usuário é obrigatório.")
        UUID idUsuario,

        @NotNull(message = "O id da unidade é obrigatório.")
        UUID idUnidade
) {
}
