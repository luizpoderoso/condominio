/** Tipos espelhando os DTOs do back-end (módulo de Portaria). */

/** VisitanteResponseDTO — o `cpf` vem só com os 11 dígitos, sem máscara. */
export interface Visitante {
    id: string;
    nome: string;
    cpf: string;
}

/** VisitanteRequestDTO — nome até 120 caracteres; CPF só com os 11 dígitos (coluna CHAR(11)). */
export interface RegistrarVisitanteRequest {
    nome: string;
    cpf: string;
}

/** Filtros da listagem de visitantes ativos (`nome` + paginação). */
export interface FiltrosVisitantes {
    nome?: string;
    page?: number;
    size?: number;
}
