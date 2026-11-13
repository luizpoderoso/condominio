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
