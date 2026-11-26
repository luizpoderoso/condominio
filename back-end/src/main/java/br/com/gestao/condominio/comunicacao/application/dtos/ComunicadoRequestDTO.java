package br.com.gestao.condominio.comunicacao.application.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ComunicadoRequestDTO(
        @NotBlank(message = "O título é obrigatório")
        @Size(max = 100, message = "O título deve ter no máximo 100 caracteres")
        String titulo,

        @NotBlank(message = "O conteúdo é obrigatório")
        String conteudo
) {}
