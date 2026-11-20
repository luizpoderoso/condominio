/** Tipos espelhando os DTOs do back-end (módulo de Finanças). */

export type StatusDespesa = 'ATIVA' | 'INATIVA';

/** DespesaResponseDTO — `mesReferencia` no formato `AAAA-MM`. */
export interface Despesa {
    id: string;
    valor: number;
    detalhes: string;
    mesReferencia: string;
    status: StatusDespesa;
}

/** DespesaRequestDTO (criação e atualização). */
export interface DespesaRequest {
    valor: number;
    detalhes: string;
    mesReferencia: string;
}

/** Filtros da listagem (DespesaFiltroDTO + paginação). `mes` no formato `AAAA-MM`. */
export interface FiltrosDespesas {
    status?: StatusDespesa | '';
    mes?: string;
    page?: number;
    size?: number;
}

export type StatusCobranca = 'PENDENTE' | 'PAGA';
export type StatusInadimplencia = 'ADIMPLENTE' | 'INADIMPLENTE';

/** CobrancaResponseDTO — `mesReferencia` em `AAAA-MM`; datas em `AAAA-MM-DD`. */
export interface Cobranca {
    idCobranca: string;
    idUnidade: string;
    unidadeNome: string;
    unidadeBloco: string;
    idTransacao: string | null;
    valorBase: number;
    dataVencimento: string;
    mesReferencia: string;
    status: StatusCobranca;
    dataPagamento: string | null;
}

/** PagamentoCobrancaResponseDTO: o que o morador precisa para pagar (link da página do gateway). `expiraEm` é um instante ISO e pode vir nulo. */
export interface PagamentoCobranca {
    idCobranca: string;
    idTransacao: string;
    valor: number;
    linkPagamento: string;
    expiraEm: string | null;
}

/** ValorBaseCobrancaResponseDTO: a cota que cada unidade pagará no mês. */
export interface ValorBaseCobranca {
    mesReferencia: string;
    totalDespesas: number;
    quantidadeUnidades: number;
    valorBase: number;
}

/** RegistrarCobrancaRequestDTO: o valor não é informado, o sistema calcula. */
export interface EmitirCobrancasRequest {
    mesReferencia: string;
    dataVencimento: string;
}

/** Filtros da listagem (CobrancaFiltroDTO + paginação). */
export interface FiltrosCobrancas {
    idUnidade?: string;
    status?: StatusCobranca | '';
    statusInadimplencia?: StatusInadimplencia | '';
    mesReferencia?: string;
    page?: number;
    size?: number;
}
