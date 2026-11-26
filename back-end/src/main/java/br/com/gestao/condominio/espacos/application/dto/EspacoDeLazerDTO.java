package br.com.gestao.condominio.espacos.application.dto;

import java.util.UUID;

public record EspacoDeLazerDTO(
        UUID id,
        String nome,
        Integer capacidadeMaxima
) {}