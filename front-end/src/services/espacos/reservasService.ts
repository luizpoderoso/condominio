/** Serviço de Reservas: cada função chama uma rota da API do módulo de Espaços. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type {
    EspacoDeLazer,
    FiltrosReservas,
    Reserva,
    SolicitarReservaRequest,
    Turno,
    Unidade,
} from './tipos';

// ---------- Solicitar Reserva ----------

/** GET /espacos */
export function listarEspacosAtivos(): Promise<EspacoDeLazer[]> {
    return apiRequest('/espacos');
}

/** GET /espacos/{idEspaco}/turnos-disponiveis?data= */
export function buscarTurnosDisponiveis(idEspaco: string, data: string): Promise<Turno[]> {
    return apiRequest(`/espacos/${encodeURIComponent(idEspaco)}/turnos-disponiveis?${new URLSearchParams({ data })}`, {
        mensagens: { 404: 'Espaço de lazer não encontrado.' },
    });
}

/** GET /espacos/unidades-vinculadas — unidades habitacionais ativas do morador logado. */
export function listarMinhasUnidades(): Promise<Unidade[]> {
    return apiRequest('/espacos/unidades-vinculadas');
}

/** POST /espacos/{idEspaco}/reservas */
export function solicitarReserva(idEspaco: string, dados: SolicitarReservaRequest): Promise<Reserva> {
    return apiRequest(`/espacos/${encodeURIComponent(idEspaco)}/reservas`, {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'O espaço não está disponível para reserva, o turno é inválido ou a data já passou.',
            403: 'Você não possui vínculo com esta unidade habitacional.',
            422: 'Esta unidade não pode solicitar reservas: verifique se ela está ativa e sem pendências financeiras.',
            404: 'Unidade habitacional não encontrada.',
            409: 'O turno selecionado já foi reservado. Escolha outro turno.',
        },
    });
}

// ---------- Gerenciar Reservas ----------

/**
 * GET /espacos/reservas?idUnidade=&dataInicio=&dataFim=&page=&size= — da mais recente para a mais antiga.
 * Morador recebe apenas as reservas das suas unidades.
 */
export function listarReservas(filtros: FiltrosReservas = {}): Promise<Pagina<Reserva>> {
    return apiRequest(`/espacos/reservas${montarConsulta(filtros)}`, {
        mensagens: { 400: 'Período inválido: a data inicial deve ser anterior ou igual à data final.' },
    });
}

/** PATCH /espacos/reservas/{idReserva}/cancelar */
export function cancelarReserva(idReserva: string): Promise<Reserva> {
    return apiRequest(`/espacos/reservas/${encodeURIComponent(idReserva)}/cancelar`, {
        method: 'PATCH',
        mensagens: { 403: 'O Morador não pode cancelar uma reserva de terceiros.' },
    });
}
