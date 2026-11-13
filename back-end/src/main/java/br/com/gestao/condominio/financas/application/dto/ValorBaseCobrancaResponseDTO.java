package br.com.gestao.condominio.financas.application.dto;

import java.math.BigDecimal;

public record ValorBaseCobrancaResponseDTO(
        BigDecimal totalDespesas,
        int quantidadeUnidades,
        BigDecimal valorBase
) {}
