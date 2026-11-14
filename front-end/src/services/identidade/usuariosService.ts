/** Serviço de Usuários: cada função chama uma rota da API do módulo de Identidade (ManterUsuariosController). */
import { apiRequest, montarConsulta } from '@/services/api';
import type { CadastrarUsuarioRequest, FiltrosUsuarios, Usuario } from './tipos';

/** GET /usuarios?busca=&status= — Porteiro, Síndico e Administrador. Ordenado pelo nome. */
export function listarUsuarios(filtros: FiltrosUsuarios = {}): Promise<Usuario[]> {
    return apiRequest(`/usuarios${montarConsulta(filtros)}`);
}

/** POST /usuarios — Porteiro, Síndico e Administrador. O usuário é criado ativo e ainda sem papéis. */
export function cadastrarUsuario(dados: CadastrarUsuarioRequest): Promise<Usuario> {
    return apiRequest('/usuarios', {
        method: 'POST',
        body: dados,
        mensagens: { 409: 'O usuário já foi cadastrado.' },
    });
}

/** GET /usuarios/{id} — Porteiro, Síndico e Administrador. Traz também os papéis do usuário. */
export function buscarUsuario(id: string): Promise<Usuario> {
    return apiRequest(`/usuarios/${encodeURIComponent(id)}`, {
        mensagens: { 404: 'Usuário não encontrado.' },
    });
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
