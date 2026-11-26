package br.com.gestao.condominio.espacos.application.dto;

import java.time.LocalTime;
import java.util.UUID;

public record TurnoDTO(
        UUID id,
        LocalTime horarioInicio,
        LocalTime horarioTermino
) {}