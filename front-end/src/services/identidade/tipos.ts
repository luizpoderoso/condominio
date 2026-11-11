/** Tipos do módulo de Identidade e Acesso (UC01 — Iniciar Sessão). */

/** Papéis do sistema (enum `papel` no banco). */
export type Perfil = 'MORADOR' | 'PORTEIRO' | 'SINDICO' | 'ADMINISTRADOR';

export const ROTULO_PERFIL: Record<Perfil, string> = {
    MORADOR: 'Morador',
    PORTEIRO: 'Porteiro',
    SINDICO: 'Síndico',
    ADMINISTRADOR: 'Administrador',
};

/** Corpo do POST /auth/login. */
export interface LoginRequest {
    email: string;
    senha: string;
}

export interface UsuarioAutenticado {
    id: string;
    nomeCompleto: string;
    email: string;
}

/** Resposta do POST /auth/login (SessaoAutorizadaDTO no diagrama do UC01). */
export interface SessaoAutorizada {
    token: string;
    usuario: UsuarioAutenticado;
    papeis: Perfil[];
}

/** Sessão guardada no navegador: a resposta do login + o perfil escolhido pelo usuário. */
export interface Sessao extends SessaoAutorizada {
    perfilAtivo: Perfil | null;
}
