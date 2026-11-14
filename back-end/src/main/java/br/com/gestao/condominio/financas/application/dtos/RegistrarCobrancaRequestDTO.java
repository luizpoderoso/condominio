package br.com.gestao.condominio.financas.application.dtos;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.YearMonth;

/** O valor da cobrança não vem do cliente: é sempre calculado pelo sistema (RF40). */
public record RegistrarCobrancaRequestDTO (
    @NotNull(message = "O mês de referência é obrigatório")
    YearMonth mesReferencia,

    @NotNull(message = "A data de vencimento é obrigatória")
    LocalDate dataVencimento
){}
