package br.com.gestao.condominio.financas.application.dtos;

import br.com.gestao.condominio.financas.domain.entities.Despesa;
import br.com.gestao.condominio.financas.domain.enums.StatusDespesa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record DespesaResponseDTO(
        UUID id,
        BigDecimal valor,
        String detalhes,
        LocalDate mesReferencia,
        StatusDespesa status
) {
    public static DespesaResponseDTO de(Despesa d) {
        return new DespesaResponseDTO(
                d.getId(),
                d.getValor(),
                d.getDetalhes(),
                d.getMesReferencia(),
                d.getStatus()
        );
    }
}
