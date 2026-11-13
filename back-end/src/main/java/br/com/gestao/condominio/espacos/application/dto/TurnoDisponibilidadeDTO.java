package br.com.gestao.condominio.espacos.application.dto;

import java.time.LocalTime;
import java.util.UUID;

/** Turno de um espaço de lazer e se ele está livre na data consultada. */
public record TurnoDisponibilidadeDTO(
        UUID id,
        LocalTime horarioInicio,
        LocalTime horarioTermino,
        boolean disponivel
) {}
