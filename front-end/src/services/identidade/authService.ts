/**
- Iniciar Sessão (e Encerrar Sessão).
- O login tem duas etapas: credenciais → escolha do papel.
 */
import { apiRequest } from '@/services/api';
import type { LoginRequest, PreAutenticacao, SelecionarPapelRequest, SessaoAutorizada } from './tipos';

/** POST /api/auth/login — etapa 1: valida e-mail e senha, devolvendo o token de pré-autenticação e os papéis do usuário. */
export function iniciarSessao(credenciais: LoginRequest): Promise<PreAutenticacao> {
    return apiRequest('/auth/login', {
        method: 'POST',
        body: credenciais,
        mensagens: {
            401: 'Credenciais inválidas ou usuário inativo.',
            403: 'Usuário sem perfil de acesso.',
        },
    });
}

/** POST /api/auth/selecionar-papel — etapa 2: troca a pré-autenticação pelo token de acesso no papel escolhido. */
export function selecionarPapel(requisicao: SelecionarPapelRequest): Promise<SessaoAutorizada> {
    return apiRequest('/auth/selecionar-papel', {
        method: 'POST',
        body: requisicao,
        mensagens: {
            401: 'Sua autenticação expirou. Entre novamente.',
            403: 'Você não possui o perfil selecionado.',
        },
    });
}

/** POST /api/auth/logout — revoga a sessão no servidor (Sessao.revogar()). */
export function encerrarSessao(): Promise<void> {
    return apiRequest('/auth/logout', { method: 'POST' });
}

/**
 * POST /api/auth/inativar — inativa a conta do usuário logado e revoga todas as suas sessões.
 * Falha se a conta já estiver inativa (409) ou se houver pendências financeiras (regra de negócio).
 */
export function inativarPropriaConta(): Promise<void> {
    return apiRequest('/auth/inativar', {
        method: 'POST',
        mensagens: {
            404: 'Usuário não encontrado.',
            409: 'Esta conta já está inativa.',
        },
    });
}
