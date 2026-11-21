/** Serviço de Cobranças: cada função chama uma rota da API do módulo de Finanças. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { Cobranca, EmitirCobrancasRequest, FiltrosCobrancas, PagamentoCobranca, ValorBaseCobranca } from './tipos';

/** GET /cobrancas — Morador (só as suas unidades), Síndico e Administrador. */
export function listarCobrancas(filtros: FiltrosCobrancas = {}): Promise<Pagina<Cobranca>> {
    return apiRequest(`/cobrancas${montarConsulta(filtros)}`, {
        mensagens: {
            403: 'Você não tem permissão para consultar cobranças.',
            404: 'Unidade habitacional não encontrada.',
        },
    });
}

/** GET /cobrancas/valor-base?mesReferencia=AAAA-MM — somente Administrador. Recusa mês sem despesas ativas. */
export function consultarValorBase(mesReferencia: string): Promise<ValorBaseCobranca> {
    return apiRequest(`/cobrancas/valor-base${montarConsulta({ mesReferencia })}`, {
        mensagens: { 403: 'Apenas o Administrador pode calcular o valor da cobrança.' },
    });
}

/** POST /cobrancas — somente Administrador. Emite uma cobrança por unidade ativa e ocupada. */
export function emitirCobrancas(dados: EmitirCobrancasRequest): Promise<Cobranca[]> {
    return apiRequest('/cobrancas', {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'Informe o mês de referência e a data de vencimento.',
            403: 'Apenas o Administrador pode emitir cobranças.',
        },
    });
}

/** POST /cobrancas/{id}/pagamento — somente Morador, só para cobrança de uma unidade sua */
export function pagarCobranca(idCobranca: string): Promise<PagamentoCobranca> {
    return apiRequest(`/cobrancas/${idCobranca}/pagamento`, {
        method: 'POST',
        mensagens: {
            403: 'Apenas o Morador pode pagar cobranças.',
            404: 'Cobrança não encontrada.',
            409: 'Esta cobrança já está paga ou o pagamento está sendo confirmado.',
            503: 'O serviço de pagamentos está indisponível no momento. Tente novamente mais tarde.',
        },
    });
}

/** POST /cobrancas/{id}/pagamento-manual — somente Administrador. Dá baixa em uma cobrança pendente na data informada */
export function darBaixaCobranca(idCobranca: string, dataPagamento: string): Promise<Cobranca> {
    return apiRequest(`/cobrancas/${idCobranca}/pagamento-manual`, {
        method: 'POST',
        body: { dataPagamento },
        mensagens: {
            400: 'Informe a data do pagamento.',
            403: 'Apenas o Administrador pode dar baixa em cobranças.',
            404: 'Cobrança não encontrada.',
            409: 'Esta cobrança já está paga.',
        },
    });
}
