package br.com.gestao.condominio.financas.application.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RegistrarCobrancaRequestDTO (
    @NotNull(message = "O mês de referência é obrigatório")
    LocalDate mesReferencia,

    @NotNull(message = "A data de vencimento é obrigatória")
    LocalDate dataVencimento,

    BigDecimal valorBase
){}