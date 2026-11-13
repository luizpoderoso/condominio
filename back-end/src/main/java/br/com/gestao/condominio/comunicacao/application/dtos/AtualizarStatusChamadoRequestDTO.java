package br.com.gestao.condominio.comunicacao.application.dtos;

import br.com.gestao.condominio.comunicacao.domain.enums.StatusChamado;
import jakarta.validation.constraints.NotNull;

public record AtualizarStatusChamadoRequestDTO(
        @NotNull(message = "O status do chamado não pode ser nulo")
        StatusChamado novoStatus
) {}
