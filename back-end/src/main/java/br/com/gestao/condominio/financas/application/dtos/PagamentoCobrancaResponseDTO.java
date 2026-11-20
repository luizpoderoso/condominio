package br.com.gestao.condominio.financas.application.dtos;

import br.com.gestao.condominio.financas.application.gateway.DadosPagamento;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** dados para o morador pagar: o link da página de pagamento do gateway */
public record PagamentoCobrancaResponseDTO(
        UUID idCobranca,
        String idTransacao,
        BigDecimal valor,
        String linkPagamento,
        OffsetDateTime expiraEm
) {
    public static PagamentoCobrancaResponseDTO de(UUID idCobranca, DadosPagamento pagamento) {
        return new PagamentoCobrancaResponseDTO(
                idCobranca,
                pagamento.idTransacao(),
                pagamento.valor(),
                pagamento.linkPagamento(),
                pagamento.expiraEm());
    }
}
