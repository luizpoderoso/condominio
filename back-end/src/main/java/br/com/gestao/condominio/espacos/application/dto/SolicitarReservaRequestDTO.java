package br.com.gestao.condominio.espacos.application.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record SolicitarReservaRequestDTO(
        @NotNull(message = "A data da reserva é obrigatória")
        @FutureOrPresent(message = "A data da reserva deve ser no futuro ou presente")
        LocalDate data,

        @NotNull(message = "O ID do turno é obrigatório")
        UUID idTurno,

        @NotNull(message = "O ID da unidade habitacional é obrigatório")
        UUID idUnidade
) {}