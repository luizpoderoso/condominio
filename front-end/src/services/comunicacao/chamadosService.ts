/** Serviço de Chamados: cada função chama uma rota da API do módulo de Comunicação. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { AbrirChamadoRequest, Chamado, ChamadoResumo, FiltrosChamados, Pagina, StatusChamado } from './tipos';

/**
 * GET /chamados
 * Morador recebe só os chamados das suas unidades; Porteiro, Síndico e Administrador recebem todos.
 * A ordem (aberto, em andamento, finalizado, cancelado) vem da API.
 */
export function listarChamados(filtros: FiltrosChamados = {}): Promise<Pagina<ChamadoResumo>> {
    return apiRequest(`/chamados${montarConsulta(filtros)}`, {
        mensagens: { 400: 'Período inválido: a data inicial deve ser anterior ou igual à data final.' },
    });
}

/** GET /chamados/{id} — chamado de outra unidade responde 404 para o Morador. */
export function buscarChamado(id: string): Promise<Chamado> {
    return apiRequest(`/chamados/${encodeURIComponent(id)}`, {
        mensagens: { 404: 'Chamado não encontrado.' },
    });
}

/** GET /chamados/{id}/status-disponiveis — somente Porteiro, Síndico e Administrador. */
export function listarStatusDisponiveis(id: string): Promise<StatusChamado[]> {
    return apiRequest(`/chamados/${encodeURIComponent(id)}/status-disponiveis`, {
        mensagens: {
            403: 'Apenas a equipe do condomínio pode alterar o status de um chamado.',
            404: 'Chamado não encontrado.',
        },
    });
}

/** PATCH /chamados/{id}/status — somente Porteiro, Síndico e Administrador. */
export function atualizarStatusChamado(id: string, novoStatus: StatusChamado): Promise<Chamado> {
    return apiRequest(`/chamados/${encodeURIComponent(id)}/status`, {
        method: 'PATCH',
        body: { novoStatus },
        mensagens: {
            400: 'Escolha um status válido.',
            403: 'Apenas a equipe do condomínio pode alterar o status de um chamado.',
            404: 'Chamado não encontrado.',
            409: 'O chamado foi alterado por outra pessoa. Feche e abra o chamado de novo.',
            422: 'Esta mudança de status não é permitida para o chamado.',
        },
    });
}

/** POST /chamados — somente Morador, para uma das suas unidades. */
export function abrirChamado(dados: AbrirChamadoRequest): Promise<Chamado> {
    return apiRequest('/chamados', {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'Informe o título (até 100 caracteres) e a descrição do chamado.',
            403: 'Apenas moradores podem abrir chamados.',
            404: 'Unidade não encontrada entre as suas unidades.',
        },
    });
}
