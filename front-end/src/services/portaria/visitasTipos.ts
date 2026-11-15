/** Tipos espelhando os DTOs do back-end (módulo de Portaria — Visitas). */

/** VisitaResponseDTO — a unidade visitada vem como nome + bloco; `dataEHoraVisita` é um instante ISO. */
export interface Visita {
    id: string;
    nomeUnidade: string;
    blocoUnidade: string;
    dataEHoraVisita: string;
}

/** VisitaRequestDTO — o visitante e a unidade visitada são obrigatórios; a data/hora é a do servidor. */
export interface RegistrarVisitaRequest {
    idUnidadeDestino: string;
    idVisitante: string;
}

/** Paginação das visitas de um visitante (mais recentes primeiro, ordem definida pela API). */
export interface FiltrosVisitas {
    page?: number;
    size?: number;
}
