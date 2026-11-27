/** Serviço de Usuários: cada função chama uma rota da API do módulo de Identidade (ManterUsuariosController). */
import { apiRequest, montarConsulta } from '@/services/api';
import type { Pagina } from '@/services/comunicacao/tipos';
import type { AtualizarUsuarioRequest, CadastrarUsuarioRequest, FiltrosUsuarios, SenhaRedefinida, Usuario } from './tipos';

/** GET /usuarios?busca=&status=&papel=&page=&size= — Porteiro, Síndico e Administrador. Ordenado pelo nome. */
export function listarUsuarios(filtros: FiltrosUsuarios = {}): Promise<Pagina<Usuario>> {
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
 * PATCH /usuarios/{id} — só Administrador. Envia apenas os campos alterados.
 * Falha para usuário inativo, para a própria conta e se o e-mail ou o CPF já pertencerem a outro usuário (409).
 * A resposta não traz os papéis.
 */
export function atualizarUsuario(id: string, dados: AtualizarUsuarioRequest): Promise<Usuario> {
    return apiRequest(`/usuarios/${encodeURIComponent(id)}`, {
        method: 'PATCH',
        body: dados,
        mensagens: { 404: 'Usuário não encontrado.', 409: 'Já existe um usuário com esse e-mail ou CPF.' },
    });
}

/**
 * POST /usuarios/{id}/inativacao — só Administrador. Soft delete: revoga as sessões ativas do usuário.
 * Falha se for a própria conta ou se houver pendências financeiras (regra de negócio).
 */
export function inativarUsuario(id: string): Promise<void> {
    return apiRequest(`/usuarios/${encodeURIComponent(id)}/inativacao`, {
        method: 'POST',
        mensagens: { 404: 'Usuário não encontrado.', 409: 'O usuário já está inativo.' },
    });
}

/**
 * POST /usuarios/{id}/redefinir-senha — só Administrador. Troca a senha por uma nova aleatória e encerra as sessões do usuário.
 * A nova senha só vem nesta resposta. Falha para a própria conta e para usuário inativo (regra de negócio).
 */
export function redefinirSenhaDoUsuario(id: string): Promise<SenhaRedefinida> {
    return apiRequest(`/usuarios/${encodeURIComponent(id)}/redefinir-senha`, {
        method: 'POST',
        mensagens: { 404: 'Usuário não encontrado.' },
    });
}
