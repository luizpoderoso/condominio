package br.com.gestao.condominio.financas.application.dtos;

import br.com.gestao.condominio.financas.domain.entities.Despesa;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

public record DespesaResponseDTO(
        UUID id,
        BigDecimal valor,
        String detalhes,
        YearMonth mesReferencia,
        StatusDespesa status
) {
    public static DespesaResponseDTO de(Despesa despesa) {
        return new DespesaResponseDTO(
                despesa.getId(),
                despesa.getValor(),
                despesa.getDetalhes(),
                YearMonth.from(despesa.getMesReferencia()),
                despesa.getStatus()
        );
    }
}
