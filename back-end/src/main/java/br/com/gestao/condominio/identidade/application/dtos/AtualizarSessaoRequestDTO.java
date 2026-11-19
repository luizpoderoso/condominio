package br.com.gestao.condominio.identidade.application.dtos;

import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.UUID;

public record AtualizarSessaoRequestDTO(
        @NotBlank(message = "O token de acesso é obrigatório.")
        String token,

        @NotBlank(message = "O token de atualização é obrigatório.")
        @UUID(message = "O token de atualização deve estar em um formato válido.")
        String refreshToken
) {
}
