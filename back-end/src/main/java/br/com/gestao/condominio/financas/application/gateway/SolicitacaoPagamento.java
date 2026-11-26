package br.com.gestao.condominio.financas.application.gateway;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record SolicitacaoPagamento(
        UUID idCobranca,
        BigDecimal valor,
        String descricao,
        String emailPagador,
        OffsetDateTime expiraEm
) {}
