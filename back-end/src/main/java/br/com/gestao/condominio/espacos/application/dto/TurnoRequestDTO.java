package br.com.gestao.condominio.espacos.application.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;
import java.util.UUID;

/** Turno informado no cadastro ou na edição de um espaço de lazer. {@code id} nulo indica um turno novo. */
public record TurnoRequestDTO(
        UUID id,

        @NotNull(message = "O horário de início do turno é obrigatório")
        LocalTime horarioInicio,

        @NotNull(message = "O horário de término do turno é obrigatório")
        LocalTime horarioTermino
) {}
