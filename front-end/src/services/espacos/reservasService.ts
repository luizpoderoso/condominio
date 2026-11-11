/** Serviço de Reservas: cada função chama uma rota da API do módulo de Espaços. */
import { apiRequest } from '@/services/api';
import type {
    EspacoDeLazer,
    FiltrosReservas,
    Reserva,
    SolicitarReservaRequest,
    Turno,
    Unidade,
} from './tipos';

// ---------- UC04: Solicitar Reserva ----------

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

/**
 * GET /espacos/unidades-vinculadas — PENDENTE NO BACK-END.
 * O diagrama do UC04 prevê que a tela liste as unidades do morador, mas a API ainda
 * não tem essa rota; até ela existir, a chamada falha com 404 e a tela avisa.
 */
export function listarMinhasUnidades(): Promise<Unidade[]> {
    return apiRequest('/espacos/unidades-vinculadas', {
        mensagens: { 404: 'A API ainda não informa as unidades vinculadas ao morador (rota pendente no back-end).' },
    });
}

/** POST /espacos/{idEspaco}/reservas */
export function solicitarReserva(idEspaco: string, dados: SolicitarReservaRequest): Promise<Reserva> {
    return apiRequest(`/espacos/${encodeURIComponent(idEspaco)}/reservas`, {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'O espaço não está disponível para reserva, o turno é inválido ou a data já passou.',
            403: 'Não é possível reservar para esta unidade: verifique o vínculo e as pendências financeiras.',
            404: 'Unidade habitacional não encontrada.',
            409: 'O turno selecionado já foi reservado. Escolha outro turno.',
        },
    });
}

// ---------- UC05: Gerenciar Reservas ----------

/** GET /espacos/reservas — Morador recebe apenas as reservas das suas unidades. */
export function listarReservas(filtros: FiltrosReservas = {}): Promise<Reserva[]> {
    const parametros = new URLSearchParams(
        Object.entries(filtros).filter((par): par is [string, string] => Boolean(par[1])),
    );
    const consulta = parametros.toString() ? `?${parametros}` : '';
    return apiRequest(`/espacos/reservas${consulta}`, {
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
