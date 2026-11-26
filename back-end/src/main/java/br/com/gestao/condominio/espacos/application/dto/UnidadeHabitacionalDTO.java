package br.com.gestao.condominio.espacos.application.dto;

import java.util.UUID;

public record UnidadeHabitacionalDTO(
        UUID id,
        String nome,
        String bloco
) {}
