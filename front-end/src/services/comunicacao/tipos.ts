/** Tipos espelhando os DTOs do back-end (módulo de Comunicação). */

/** Página devolvida pelo Spring Data (`Page<T>`). `number` começa em 0. */
export interface Pagina<T> {
    content: T[];
    totalElements: number;
    totalPages: number;
    number: number;
    size: number;
}

export type StatusComunicado = 'ATIVO' | 'INATIVO';

/** ComunicadoResponseDTO — `dataPublicacao` é um instante ISO. */
export interface Comunicado {
    id: string;
    titulo: string;
    conteudo: string;
    dataPublicacao: string;
    status: StatusComunicado;
    nomeEmissor: string;
}

/** ComunicadoRequestDTO */
export interface PublicarComunicadoRequest {
    titulo: string;
    conteudo: string;
}

/** Filtros da listagem (ComunicadoFiltroDTO + paginação). `de` e `ate` no formato `AAAA-MM-DD`. */
export interface FiltrosComunicados {
    status?: StatusComunicado;
    de?: string;
    ate?: string;
    page?: number;
    size?: number;
}

export type StatusChamado = 'ABERTO' | 'EM_ANDAMENTO' | 'FINALIZADO' | 'CANCELADO';

export const ROTULO_STATUS_CHAMADO: Record<StatusChamado, string> = {
    ABERTO: 'Aberto',
    EM_ANDAMENTO: 'Em andamento',
    FINALIZADO: 'Finalizado',
    CANCELADO: 'Cancelado',
};

/** HistoricoChamadoResponseDTO */
export interface HistoricoChamado {
    statusRegistrado: StatusChamado;
    dataAlteracao: string;
}

/** ChamadoResumoResponseDTO — item da listagem. */
export interface ChamadoResumo {
    id: string;
    titulo: string;
    unidadeId: string;
    nomeUnidade: string;
    blocoUnidade: string;
    dataAbertura: string;
    status: StatusChamado;
}

/** ChamadoResponseDTO — detalhe, com a descrição e o histórico de mudanças de status. */
export interface Chamado extends ChamadoResumo {
    descricao: string;
    historico: HistoricoChamado[];
}

/** AlterarStatusChamadoRequestDTO */
export interface AlterarStatusChamadoRequest {
    novoStatus: StatusChamado;
}

/** Filtros da listagem de chamados (ChamadoFiltroDTO + paginação). `de` e `ate` no formato `AAAA-MM-DD`. */
export interface FiltrosChamados {
    titulo?: string;
    de?: string;
    ate?: string;
    page?: number;
    size?: number;
}

/** AbrirChamadoRequestDTO */
export interface AbrirChamadoRequest {
    unidadeId: string;
    titulo: string;
    descricao: string;
}
