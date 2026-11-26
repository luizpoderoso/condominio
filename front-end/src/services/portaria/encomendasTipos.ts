/** Tipos espelhando os DTOs do back-end (módulo de Portaria — Encomendas). */

export type StatusEncomenda = 'PENDENTE' | 'ENTREGUE' | 'CANCELADA';
export type PorteEncomenda = 'PEQUENO' | 'MEDIO' | 'GRANDE';

export const ROTULO_STATUS_ENCOMENDA: Record<StatusEncomenda, string> = {
    PENDENTE: 'Pendente',
    ENTREGUE: 'Entregue',
    CANCELADA: 'Cancelada',
};

export const ROTULO_PORTE_ENCOMENDA: Record<PorteEncomenda, string> = {
    PEQUENO: 'Pequeno',
    MEDIO: 'Médio',
    GRANDE: 'Grande',
};

/** EncomendaResponseDTO — `porte` e `descricaoAdicional` são opcionais no registro. */
export interface Encomenda {
    id: string;
    unidadeDestinoNome: string;
    unidadeDestinoBloco: string;
    descricaoAdicional: string | null;
    /** Instante ISO do recebimento na portaria. */
    dataRecebimento: string;
    porte: PorteEncomenda | null;
    status: StatusEncomenda;
}

/** EncomendaRequestDTO — só a unidade é obrigatória; descrição até 255 caracteres. */
export interface RegistrarEncomendaRequest {
    idUnidadeDestino: string;
    porte?: PorteEncomenda;
    descricaoAdicional?: string;
}

/** Filtros da listagem: `de` e `ate` são instantes ISO; `status` e paginação são opcionais. */
export interface FiltrosEncomendas {
    de?: string;
    ate?: string;
    status?: StatusEncomenda;
    page?: number;
    size?: number;
}
