/** Serviço de Usuários: cada função chama uma rota da API do módulo de Identidade (ManterUsuariosController). */
import { apiRequest, montarConsulta } from '@/services/api';
import type { FiltrosUsuarios, Usuario } from './tipos';

/** GET /usuarios?busca=&status= — Porteiro, Síndico e Administrador. Ordenado pelo nome. */
export function listarUsuarios(filtros: FiltrosUsuarios = {}): Promise<Usuario[]> {
    return apiRequest(`/usuarios${montarConsulta(filtros)}`);
}

/**
 * DELETE /usuarios/{id} — só Administrador. Soft delete: revoga as sessões ativas do usuário.
 * Falha se for a própria conta ou se houver pendências financeiras (regra de negócio).
 */
export function inativarUsuario(id: string): Promise<void> {
    return apiRequest(`/usuarios/${encodeURIComponent(id)}`, {
        method: 'DELETE',
        mensagens: { 404: 'Usuário não encontrado.', 409: 'O usuário já está inativo.' },
    });
}
