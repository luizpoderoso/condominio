package br.com.gestao.condominio.identidade.application.dtos;

import br.com.gestao.condominio.identidade.domain.enums.Papel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Etapa 2 do login: troca o token de pré-autenticação pelo token de acesso no papel escolhido. */
public record SelecionarPapelRequestDTO(
        @NotBlank(message = "O token de pré-autenticação deve ser informado")
        String preAuthToken,

        @NotNull(message = "O papel do usuário deve ser informado")
        Papel papel
) {
}
