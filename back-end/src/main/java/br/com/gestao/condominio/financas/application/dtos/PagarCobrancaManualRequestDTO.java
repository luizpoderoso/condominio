package br.com.gestao.condominio.financas.application.dtos;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record PagarCobrancaManualRequestDTO(
        @NotNull
        LocalDate dataPagamento
) {}
