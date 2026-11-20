/** Serviço de Espaços de Lazer: cada função chama uma rota da API do módulo de Espaços. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { EspacoDeLazerDetalhe, FiltrosEspacos, SalvarEspacoRequest, TurnoDisponibilidade } from './tipos';

const BASE = '/espacos/espacos-de-lazer';
const NAO_ENCONTRADO = 'Espaço de lazer não encontrado.';

// ---------- Visualizar Espaços de Lazer (todos os perfis) ----------

/** GET /espacos/espacos-de-lazer?busca=&status=&page=&size= — espaços ativos e inativos, ordenados pelo nome. */
export function listarEspacos(filtros: FiltrosEspacos = {}): Promise<Pagina<EspacoDeLazerDetalhe>> {
    return apiRequest(`${BASE}${montarConsulta(filtros)}`);
}

/** GET /espacos/espacos-de-lazer/{id}/disponibilidade?data= — `data` no formato `AAAA-MM-DD`. */
export function consultarDisponibilidade(id: string, data: string): Promise<TurnoDisponibilidade[]> {
    return apiRequest(`${BASE}/${encodeURIComponent(id)}/disponibilidade${montarConsulta({ data })}`, {
        mensagens: { 404: NAO_ENCONTRADO },
    });
}

// ---------- Manter Espaços de Lazer (Síndico e Administrador) ----------

/** POST /espacos/espacos-de-lazer — cadastra o espaço com seus turnos. */
export function cadastrarEspaco(dados: SalvarEspacoRequest): Promise<EspacoDeLazerDetalhe> {
    return apiRequest(BASE, { method: 'POST', body: dados });
}

/** PUT /espacos/espacos-de-lazer/{id} — turnos com reservas não podem ser removidos nem alterados (409). */
export function editarEspaco(id: string, dados: SalvarEspacoRequest): Promise<EspacoDeLazerDetalhe> {
    return apiRequest(`${BASE}/${encodeURIComponent(id)}`, {
        method: 'PUT',
        body: dados,
        mensagens: { 404: NAO_ENCONTRADO },
    });
}

/** POST /espacos/espacos-de-lazer/{id}/ativacao */
export function ativarEspaco(id: string): Promise<EspacoDeLazerDetalhe> {
    return apiRequest(`${BASE}/${encodeURIComponent(id)}/ativacao`, {
        method: 'POST',
        mensagens: { 404: NAO_ENCONTRADO },
    });
}

/** POST /espacos/espacos-de-lazer/{id}/inativacao — 409 se houver reservas ativas de hoje em diante. */
export function inativarEspaco(id: string): Promise<EspacoDeLazerDetalhe> {
    return apiRequest(`${BASE}/${encodeURIComponent(id)}/inativacao`, {
        method: 'POST',
        mensagens: { 404: NAO_ENCONTRADO },
    });
}
