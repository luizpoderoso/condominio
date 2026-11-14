package br.com.gestao.condominio.financas.application.dtos;

import java.math.BigDecimal;
import java.time.YearMonth;

public record ValorBaseCobrancaResponseDTO(
        YearMonth mesReferencia,
        BigDecimal totalDespesas,
        int quantidadeUnidades,
        BigDecimal valorBase
) {}
