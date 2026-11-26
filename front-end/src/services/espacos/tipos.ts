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

/** Filtros da listagem de reservas. */
export interface FiltrosReservas {
    idUnidade?: string;
    dataInicio?: string;
    dataFim?: string;
    page?: number;
    size?: number;
}

// ---------- Manter / Visualizar Unidades Habitacionais ----------

export type StatusAtividade = 'ATIVO' | 'INATIVO';
export type StatusInadimplencia = 'ADIMPLENTE' | 'INADIMPLENTE';

/** UnidadeHabitacionalDetalheDTO */
export interface UnidadeHabitacionalDetalhe {
    id: string;
    nome: string;
    bloco: string;
    statusAtividade: StatusAtividade;
    statusInadimplencia: StatusInadimplencia;
}

/** CadastrarUnidadeRequestDTO — nome até 10 e bloco até 20 caracteres. */
export interface CadastrarUnidadeRequest {
    nome: string;
    bloco: string;
}

/** Filtros da listagem de unidades. */
export interface FiltrosUnidades {
    busca?: string;
    status?: StatusAtividade;
    page?: number;
    size?: number;
}

// ---------- Manter / Visualizar Espaços de Lazer ----------

/** EspacoDeLazerDetalheDTO — turnos ordenados pelo horário de início. */
export interface EspacoDeLazerDetalhe {
    id: string;
    nome: string;
    capacidadeMaxima: number;
    status: StatusAtividade;
    turnos: Turno[];
}

/** TurnoDisponibilidadeDTO — `disponivel` é falso quando há reserva ativa na data consultada. */
export interface TurnoDisponibilidade extends Turno {
    disponivel: boolean;
}

/** TurnoRequestDTO — sem `id` para um turno novo; horários no formato `HH:mm`. */
export interface TurnoRequest {
    id?: string;
    horarioInicio: string;
    horarioTermino: string;
}

/** SalvarEspacoRequestDTO — usado no cadastro e na edição; nome até 50 caracteres. */
export interface SalvarEspacoRequest {
    nome: string;
    capacidadeMaxima: number;
    turnos: TurnoRequest[];
}

/** Filtros da listagem de espaços de lazer. */
export interface FiltrosEspacos {
    busca?: string;
    status?: StatusAtividade;
    page?: number;
    size?: number;
}
