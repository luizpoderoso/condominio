/** Serviço de Visitas: cada função chama uma rota da API do módulo de Portaria. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { FiltrosVisitas, RegistrarVisitaRequest, Visita } from './visitasTipos';

const APENAS_PORTARIA = 'Apenas o Porteiro e o Administrador podem gerenciar visitas.';

/** GET /visitantes/{id}/visitas?page=&size= — visitas do visitante, da mais recente para a mais antiga. Porteiro e Administrador. */
export function listarVisitasDoVisitante(idVisitante: string, filtros: FiltrosVisitas = {}): Promise<Pagina<Visita>> {
    return apiRequest(`/visitantes/${encodeURIComponent(idVisitante)}/visitas${montarConsulta(filtros)}`, {
        mensagens: { 403: APENAS_PORTARIA, 404: 'Visitante não encontrado.' },
    });
}

/**
 * POST /visitas — Porteiro e Administrador. A data e a hora da visita são as do servidor.
 * Falha (422) se o visitante ou a unidade estiverem inativos.
 */
export function registrarVisita(dados: RegistrarVisitaRequest): Promise<Visita> {
    return apiRequest('/visitas', {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'Escolha a unidade visitada.',
            403: APENAS_PORTARIA,
            404: 'Visitante ou unidade habitacional não encontrado.',
            422: 'Não foi possível registrar a visita. Confira se o visitante e a unidade estão ativos.',
        },
    });
}
