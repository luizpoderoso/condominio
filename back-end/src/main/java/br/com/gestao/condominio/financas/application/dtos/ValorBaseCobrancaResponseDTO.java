package br.com.gestao.condominio.financas.application.dtos;

import java.math.BigDecimal;

public record ValorBaseCobrancaResponseDTO(
        BigDecimal totalDespesas,
        int quantidadeUnidades,
        BigDecimal valorBase
) {}
