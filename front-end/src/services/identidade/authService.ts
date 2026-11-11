/**
- UC01 — Iniciar Sessão (e Encerrar Sessão).
- As rotas abaixo são o contrato esperado do back-end.
 */
import { apiRequest } from '@/services/api';
import type { LoginRequest, SessaoAutorizada } from './tipos';

/** POST /api/auth/login — valida e-mail e senha e devolve o token e os papéis do usuário. */
export function iniciarSessao(credenciais: LoginRequest): Promise<SessaoAutorizada> {
    return apiRequest('/auth/login', {
        method: 'POST',
        body: credenciais,
        mensagens: {
            // No Spring Boot definimos que tanto senha errada quanto usuário inativo retornam 401
            401: 'E-mail/senha inválidos ou usuário inativo.',
            
            // Mantido caso você decida separar os códigos de erro no back-end futuramente
            403: 'Este usuário está inativo. Procure a administração.',
        },
    });
}

/** POST /api/auth/logout — revoga a sessão no servidor (Sessao.revogar()). */
export function encerrarSessao(): Promise<void> {
    return apiRequest('/auth/logout', { method: 'POST' });
}