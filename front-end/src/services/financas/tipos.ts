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
