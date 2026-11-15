package br.com.gestao.condominio.financas.application.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.YearMonth;

public record DespesaRequestDTO(
        @NotBlank(message = "Os detalhes da despesa são obrigatórios")
        @Size(max = 255, message = "Os detalhes devem ter no máximo 255 caracteres")
        String detalhes,

        @NotNull(message = "O valor da despesa é obrigatório")
        @Positive(message = "O valor da despesa deve ser maior que zero")
        BigDecimal valor,

        @NotNull(message = "O mês de referência é obrigatório")
        YearMonth mesReferencia
) {}
