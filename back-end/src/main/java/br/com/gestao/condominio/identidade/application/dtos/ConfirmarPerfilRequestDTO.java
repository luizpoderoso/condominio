package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.constraints.NotBlank;

public record ConfirmarPerfilRequestDTO(
        @NotBlank(message = "O token não pode estar em branco")
        String tokenSessao,

        @NotBlank(message = "O papel escolhido não pode estar em branco")
        String papelEscolhido
) {
}
