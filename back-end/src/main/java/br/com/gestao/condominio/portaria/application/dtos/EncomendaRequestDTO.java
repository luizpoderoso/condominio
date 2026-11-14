package br.com.gestao.condominio.portaria.application.dtos;

import br.com.gestao.condominio.portaria.domain.enums.PorteEncomenda;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record EncomendaRequestDTO(
        @NotNull(message = "A Unidade Habitacional de destino é obrigatoria")
        UUID idUnidadeDestino,

        PorteEncomenda porte,

        @Size(max = 255, message = "A descrição deve ter no maximo 255 caracteres")
        String descricaoAdicional
) {
}
