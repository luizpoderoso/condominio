/** Serviço de Comunicados: cada função chama uma rota da API do módulo de Comunicação. */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Comunicado, FiltrosComunicados, Pagina, PublicarComunicadoRequest } from './tipos';

/**
 * GET /comunicados
 * Morador e Porteiro só recebem comunicados ativos (o back-end ignora o `status` deles).
 * Síndico e Administrador podem filtrar por status; sem filtro, vêm os ativos.
 */
export function listarComunicados(filtros: FiltrosComunicados = {}): Promise<Pagina<Comunicado>> {
    return apiRequest(`/comunicados${montarConsulta(filtros)}`, {
        mensagens: { 400: 'Período inválido: a data inicial deve ser anterior ou igual à data final.' },
    });
}

/** POST /comunicados — somente Síndico e Administrador. */
export function publicarComunicado(dados: PublicarComunicadoRequest): Promise<Comunicado> {
    return apiRequest('/comunicados', {
        method: 'POST',
        body: dados,
        mensagens: {
            400: 'Informe o título (até 100 caracteres) e o conteúdo do comunicado.',
            403: 'Apenas o Síndico e o Administrador podem publicar comunicados.',
        },
    });
}

/** POST /comunicados/{id}/inativacao — somente Síndico e Administrador. */
export function inativarComunicado(id: string): Promise<Comunicado> {
    return apiRequest(`/comunicados/${encodeURIComponent(id)}/inativacao`, {
        method: 'POST',
        mensagens: {
            403: 'Apenas o Síndico e o Administrador podem inativar comunicados.',
            404: 'Comunicado não encontrado.',
            409: 'Este comunicado já está inativo.',
        },
    });
}
