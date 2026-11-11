/**
 * UC01 — Iniciar Sessão (e Encerrar Sessão).
 * As rotas abaixo são o contrato esperado do back-end; veja front-end/README.md.
 */
import { apiRequest } from '@/services/api';
import type { LoginRequest, SessaoAutorizada } from './tipos';

/** POST /auth/login — valida e-mail e senha e devolve o token e os papéis do usuário. */
export function iniciarSessao(credenciais: LoginRequest): Promise<SessaoAutorizada> {
    return apiRequest('/auth/login', {
        method: 'POST',
        body: credenciais,
        mensagens: {
            401: 'E-mail ou senha inválidos.',
            403: 'Este usuário está inativo. Procure a administração.',
        },
    });
}

/** POST /auth/logout — revoga a sessão no servidor (Sessao.revogar()). */
export function encerrarSessao(): Promise<void> {
    return apiRequest('/auth/logout', { method: 'POST' });
}
