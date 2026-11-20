package br.com.gestao.condominio.financas.application.gateway;

import java.util.Optional;

/** porta de saída para o gateway de pagamentos */
public interface GatewayPagamento {

    // Cria um pagamento no gateway
    DadosPagamento criarPagamento(SolicitacaoPagamento solicitacao);

    // consulta um pagamento direto no gateway
    Optional<DadosPagamento> consultarPagamento(String idTransacao);

    // confere se a notificação veio mesmo do gateway */
    boolean assinaturaValida(String idTransacao, String assinatura, String idRequisicao);
}
