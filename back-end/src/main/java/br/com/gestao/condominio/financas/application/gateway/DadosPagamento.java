package br.com.gestao.condominio.financas.application.gateway;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record DadosPagamento(
        String idTransacao,
        StatusPagamentoGateway status,
        BigDecimal valor,
        String referenciaExterna,
        String linkPagamento,
        OffsetDateTime expiraEm
) {}
