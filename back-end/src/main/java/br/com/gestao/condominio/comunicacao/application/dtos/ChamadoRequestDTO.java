package br.com.gestao.condominio.comunicacao.application.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ChamadoRequestDTO(
        @NotNull(message = "O ID da unidade é obrigatório")
        UUID unidadeId,

        @NotBlank(message = "O título é obrigatório")
        @Size(max = 100, message = "O título deve ter no máximo 100 caracteres")
        String titulo,

        @NotBlank(message = "A descrição é obrigatória")
        String descricao
) {}
