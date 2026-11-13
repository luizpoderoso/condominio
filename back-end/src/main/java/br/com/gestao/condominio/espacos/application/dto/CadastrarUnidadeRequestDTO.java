package br.com.gestao.condominio.espacos.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados de uma nova unidade habitacional. */
public record CadastrarUnidadeRequestDTO(
        @NotBlank(message = "O nome da unidade é obrigatório")
        @Size(max = 10, message = "O nome da unidade deve ter no máximo 10 caracteres")
        String nome,

        @NotBlank(message = "O bloco é obrigatório")
        @Size(max = 20, message = "O bloco deve ter no máximo 20 caracteres")
        String bloco
) {}
