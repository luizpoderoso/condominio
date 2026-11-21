/** Serviço de Unidades Habitacionais: cada função chama uma rota da API do módulo de Espaços. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { CadastrarUnidadeRequest, FiltrosUnidades, StatusAtividade, UnidadeHabitacionalDetalhe } from './tipos';

const NAO_ENCONTRADA = 'Unidade habitacional não encontrada.';

// ---------- Visualizar Unidades Habitacionais ----------

/** GET /espacos/unidades?busca=&status=&page=&size= — Porteiro, Síndico e Administrador. Ordenado por bloco e nome. */
export function listarUnidades(filtros: FiltrosUnidades = {}): Promise<Pagina<UnidadeHabitacionalDetalhe>> {
    return apiRequest(`/espacos/unidades${montarConsulta(filtros)}`);
}

/**
 * GET /espacos/unidades/opcoes?status= — todas as unidades, sem paginação, para os campos de escolha
 * de unidade das outras telas. Porteiro, Síndico e Administrador.
 */
export function listarOpcoesDeUnidades(filtros: { status?: StatusAtividade } = {}): Promise<UnidadeHabitacionalDetalhe[]> {
    return apiRequest(`/espacos/unidades/opcoes${montarConsulta(filtros)}`);
}

// ---------- Manter Unidades Habitacionais ----------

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
