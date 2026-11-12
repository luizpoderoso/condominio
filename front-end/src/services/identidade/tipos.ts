/** Papéis do sistema (enum `papel` no banco). */
export type Perfil = 'MORADOR' | 'PORTEIRO' | 'SINDICO' | 'ADMINISTRADOR';

export const ROTULO_PERFIL: Record<Perfil, string> = {
    MORADOR: 'Morador',
    PORTEIRO: 'Porteiro',
    SINDICO: 'Síndico',
    ADMINISTRADOR: 'Administrador',
};

/** Corpo do POST /api/auth/login */
export interface LoginRequest {
    email: string;
    senha: string;
}

/** Resposta EXATA do Spring Boot (SessaoAutorizadaDTO) */
export interface SessaoAutorizada {
    token: string;
    papeis: Perfil[];
}

/** Dados que vamos extrair decodificando o JWT */
export interface UsuarioAutenticado {
    id: string; // Vem do "sub" do token
    nomeCompleto: string;
    email: string;
    cpf: string;
}

/** Sessão guardada no navegador (JWT decodificado + perfil escolhido) */
export interface Sessao extends SessaoAutorizada {
    usuario: UsuarioAutenticado;
    perfilAtivo: Perfil | null;
}