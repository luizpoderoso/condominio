/**
- UC01 — Iniciar Sessão (e Encerrar Sessão).
- As rotas abaixo são o contrato esperado do back-end.
 */
import { apiRequest } from '@/services/api';
import type { LoginRequest, SessaoAutorizada } from './tipos';

/** POST /api/auth/login — valida e-mail, senha e papel, devolvendo token, refreshToken e o papel. */
export function iniciarSessao(credenciais: LoginRequest): Promise<SessaoAutorizada> {
    return apiRequest('/auth/login', {
        method: 'POST',
        body: credenciais,
        mensagens: {
            401: 'Credenciais inválidas ou usuário inativo.',
            403: 'Credenciais inválidas para o perfil selecionado.',
        },
    });
}

/** POST /api/auth/logout — revoga a sessão no servidor (Sessao.revogar()). */
export function encerrarSessao(): Promise<void> {
    return apiRequest('/auth/logout', { method: 'POST' });
}