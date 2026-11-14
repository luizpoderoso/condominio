/** Serviço de Unidades Habitacionais: cada função chama uma rota da API do módulo de Espaços. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { CadastrarUnidadeRequest, FiltrosUnidades, UnidadeHabitacionalDetalhe } from './tipos';

const NAO_ENCONTRADA = 'Unidade habitacional não encontrada.';

// ---------- Visualizar Unidades Habitacionais (RF27) ----------

/** GET /espacos/unidades?busca=&status= — Porteiro, Síndico e Administrador. */
export function listarUnidades(filtros: FiltrosUnidades = {}): Promise<UnidadeHabitacionalDetalhe[]> {
    return apiRequest(`/espacos/unidades${montarConsulta(filtros)}`);
}

// ---------- Manter Unidades Habitacionais (RF25, RF26) ----------

/** POST /espacos/unidades — Síndico e Administrador. */
export function cadastrarUnidade(dados: CadastrarUnidadeRequest): Promise<UnidadeHabitacionalDetalhe> {
    return apiRequest('/espacos/unidades', {
        method: 'POST',
        body: dados,
        mensagens: { 409: 'Já existe uma unidade habitacional com este nome neste bloco.' },
    });
}

/** POST /espacos/unidades/{id}/ativacao */
export function ativarUnidade(id: string): Promise<UnidadeHabitacionalDetalhe> {
    return apiRequest(`/espacos/unidades/${encodeURIComponent(id)}/ativacao`, {
        method: 'POST',
        mensagens: { 404: NAO_ENCONTRADA, 409: 'A unidade habitacional já está ativa.' },
    });
}

/** POST /espacos/unidades/{id}/inativacao — soft delete; 409 se houver reservas ativas de hoje em diante. */
export function inativarUnidade(id: string): Promise<UnidadeHabitacionalDetalhe> {
    return apiRequest(`/espacos/unidades/${encodeURIComponent(id)}/inativacao`, {
        method: 'POST',
        mensagens: { 404: NAO_ENCONTRADA, 409: 'A unidade habitacional já está inativa.' },
    });
}
