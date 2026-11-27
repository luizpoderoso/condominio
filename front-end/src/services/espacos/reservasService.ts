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

/** GET /espacos-de-lazer/ativos */
export function listarEspacosAtivos(): Promise<EspacoDeLazer[]> {
    return apiRequest('/espacos-de-lazer/ativos');
}

/** GET /espacos-de-lazer/{idEspaco}/turnos-disponiveis?data= */
export function buscarTurnosDisponiveis(idEspaco: string, data: string): Promise<Turno[]> {
    return apiRequest(`/espacos-de-lazer/${encodeURIComponent(idEspaco)}/turnos-disponiveis?${new URLSearchParams({ data })}`, {
        mensagens: { 404: 'Espaço de lazer não encontrado.' },
    });
}

/** GET /unidades/vinculadas — unidades habitacionais ativas do morador logado. */
export function listarMinhasUnidades(): Promise<Unidade[]> {
    return apiRequest('/unidades/vinculadas');
}

/** POST /espacos-de-lazer/{idEspaco}/reservas */
export function solicitarReserva(idEspaco: string, dados: SolicitarReservaRequest): Promise<Reserva> {
    return apiRequest(`/espacos-de-lazer/${encodeURIComponent(idEspaco)}/reservas`, {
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
 * GET /reservas?idUnidade=&dataInicio=&dataFim=&page=&size= — da mais recente para a mais antiga.
 * Morador recebe apenas as reservas das suas unidades.
 */
export function listarReservas(filtros: FiltrosReservas = {}): Promise<Pagina<Reserva>> {
    return apiRequest(`/reservas${montarConsulta(filtros)}`, {
        mensagens: { 400: 'Período inválido: a data inicial deve ser anterior ou igual à data final.' },
    });
}

/** POST /reservas/{idReserva}/cancelamento */
export function cancelarReserva(idReserva: string): Promise<Reserva> {
    return apiRequest(`/reservas/${encodeURIComponent(idReserva)}/cancelamento`, {
        method: 'POST',
        mensagens: { 403: 'O Morador não pode cancelar uma reserva de terceiros.' },
    });
}
