/** Papéis do sistema (enum `papel` no banco). */
export type Perfil = 'MORADOR' | 'PORTEIRO' | 'SINDICO' | 'ADMINISTRADOR';

export const ROTULO_PERFIL: Record<Perfil, string> = {
    MORADOR: 'Morador',
    PORTEIRO: 'Porteiro',
    SINDICO: 'Síndico',
    ADMINISTRADOR: 'Administrador',
};

/** Corpo do POST /api/auth/login (etapa 1: só as credenciais) */
export interface LoginRequest {
    email: string;
    senha: string;
}

/** Resposta do POST /api/auth/login (PreAutenticacaoDTO): token curto + papéis do usuário */
export interface PreAutenticacao {
    preAuthToken: string;
    papeis: Perfil[];
}

/** Corpo do POST /api/auth/selecionar-papel (etapa 2) */
export interface SelecionarPapelRequest {
    preAuthToken: string;
    papel: Perfil;
}

/** Resposta EXATA do Spring Boot (SessaoAutorizadaDTO) */
export interface SessaoAutorizada {
    token: string;
    refreshToken: string;
    papel: Perfil;
}

/** Dados que vamos extrair decodificando o JWT */
export interface UsuarioAutenticado {
    id: string; // Vem do "sub" do token
    nomeCompleto: string;
    email: string;
    cpf: string;
}

/** Sessão guardada no navegador (JWT decodificado + perfil logado) */
export interface Sessao extends SessaoAutorizada {
    usuario: UsuarioAutenticado;
    perfilAtivo: Perfil;
}