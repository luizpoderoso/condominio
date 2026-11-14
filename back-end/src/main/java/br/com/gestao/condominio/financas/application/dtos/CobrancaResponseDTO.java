package br.com.gestao.condominio.financas.application.dtos;

import br.com.gestao.condominio.financas.domain.entities.Cobranca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record CobrancaResponseDTO(
        UUID idCobranca,
        UUID idUnidade,
        String unidadeNome,
        String unidadeBloco,
        String idTransacao,
        BigDecimal valorBase,
        LocalDate dataVencimento,
        LocalDate mesReferencia,
        String status,
        LocalDate dataPagamento
) {
    public static CobrancaResponseDTO de(Cobranca cobranca) {
        return new CobrancaResponseDTO(
                cobranca.getId(),
                cobranca.getUnidade().getId(),
                cobranca.getUnidade().getNome(),
                cobranca.getUnidade().getBloco(),
                cobranca.getIdTransacao(),
                cobranca.getValorBase(),
                cobranca.getDataVencimento(),
                cobranca.getMesReferencia(),
                cobranca.getStatus().name(),
                cobranca.getDataPagamento()
        );
    }
}
