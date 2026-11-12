/** Tipos espelhando os DTOs do back-end (módulo de Espaços). */

export type StatusReserva = 'ATIVA' | 'CANCELADA';

/** EspacoDeLazerDTO */
export interface EspacoDeLazer {
    id: string;
    nome: string;
    capacidadeMaxima: number;
}

/** TurnoDTO — horários no formato `HH:mm:ss`. */
export interface Turno {
    id: string;
    horarioInicio: string;
    horarioTermino: string;
}

export interface Unidade {
    id: string;
    nome: string;
    bloco: string;
}

/** SolicitarReservaRequestDTO — `data` no formato `AAAA-MM-DD`. */
export interface SolicitarReservaRequest {
    data: string;
    idTurno: string;
    idUnidade: string;
}

/** ReservaResponseDTO */
export interface Reserva {
    idReserva: string;
    idEspaco: string;
    espacoNome: string;
    dataReserva: string;
    horarioInicio: string;
    horarioTermino: string;
    idUnidade: string;
    unidadeNome: string;
    unidadeBloco: string;
    status: StatusReserva;
}

/** Filtros da listagem de reservas (RF24). */
export interface FiltrosReservas {
    idUnidade?: string;
    dataInicio?: string;
    dataFim?: string;
}
