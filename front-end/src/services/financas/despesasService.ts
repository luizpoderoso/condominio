/** Serviço de Despesas: cada função chama uma rota da API do módulo de Finanças. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { Despesa, DespesaRequest, FiltrosDespesas } from './tipos';

/** GET /despesas — Síndico e Administrador. Sem filtro de status, vêm ativas e inativas. */
export function listarDespesas(filtros: FiltrosDespesas = {}): Promise<Pagina<Despesa>> {
    return apiRequest(`/despesas${montarConsulta(filtros)}`, {
        mensagens: { 403: 'Apenas o Síndico e o Administrador podem consultar as despesas.' },
    });
}

/** POST /despesas — somente Administrador. A despesa nasce ativa. */
export function registrarDespesa(dados: DespesaRequest): Promise<Despesa> {
    return apiRequest('/despesas', {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'Informe os detalhes (até 255 caracteres), um valor maior que zero e o mês de referência.',
            403: 'Apenas o Administrador pode registrar despesas.',
        },
    });
}

/** PUT /despesas/{id} — somente Administrador, e só em despesa ativa. */
export function atualizarDespesa(id: string, dados: DespesaRequest): Promise<Despesa> {
    return apiRequest(`/despesas/${encodeURIComponent(id)}`, {
        method: 'PUT',
        body: dados,
        mensagens: {
            400: 'Informe os detalhes (até 255 caracteres), um valor maior que zero e o mês de referência.',
            403: 'Apenas o Administrador pode atualizar despesas.',
            404: 'Despesa não encontrada.',
        },
    });
}

/** POST /despesas/{id}/inativacao — somente Administrador. */
export function inativarDespesa(id: string): Promise<Despesa> {
    return apiRequest(`/despesas/${encodeURIComponent(id)}/inativacao`, {
        method: 'POST',
        mensagens: {
            403: 'Apenas o Administrador pode inativar despesas.',
            404: 'Despesa não encontrada.',
            409: 'Esta despesa já está inativa.',
        },
    });
}
