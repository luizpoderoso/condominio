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
    /** `AAAA-MM-DD`. Opcional porque sessões gravadas antes desse campo não o têm. */
    dataNascimento?: string;
}

/**
 * Corpo do PATCH /api/perfil-usuario/meu-perfil (AtualizarDadosCadastraisRequestDTO).
 * Campo ausente = não alterar. Só `senhaAtual` é obrigatória.
 */
export interface AtualizarDadosCadastraisRequest {
    nomeCompleto?: string;
    cpf?: string;
    dataNascimento?: string;
    email?: string;
    novaSenha?: string;
    senhaAtual: string;
}

/** Resposta do PATCH /api/perfil-usuario/meu-perfil (UsuarioResponseDTO) */
export interface UsuarioResponse {
    id: string;
    nomeCompleto: string;
    cpf: string;
    email: string;
    dataNascimento: string;
    status: 'ATIVO' | 'INATIVO';
    papeis: Perfil[];
}

/** Sessão guardada no navegador (JWT decodificado + perfil logado) */
export interface Sessao extends SessaoAutorizada {
    usuario: UsuarioAutenticado;
    perfilAtivo: Perfil;
}
/** Status da conta do usuário (enum `StatusUsuario` no back-end). */
export type StatusUsuario = 'ATIVO' | 'INATIVO';

/** PapelUsuarioDTO */
export interface PapelUsuario {
    id: string;
    papel: Perfil;
}

/** VinculoHabitacionalDTO */
export interface VinculoHabitacional {
    id: string;
    idUsuario: string;
    idUnidade: string;
}

/** UsuarioDTO — `dataNascimento` no formato `AAAA-MM-DD`; `papeis` e `vinculos` só vêm na busca detalhada. */
export interface Usuario {
    id: string;
    status: StatusUsuario;
    nomeCompleto: string;
    email: string;
    cpf: string;
    dataNascimento: string;
    papeis: PapelUsuario[] | null;
    vinculos: VinculoHabitacional[] | null;
}

/** Filtros do GET /usuarios */
export interface FiltrosUsuarios {
    busca?: string;
    status?: StatusUsuario;
    papel?: Perfil;
    page?: number;
    size?: number;
}

/** CadastrarUsuarioRequestDTO — `cpf` só com dígitos; `dataNascimento` no formato `AAAA-MM-DD`. */
export interface CadastrarUsuarioRequest {
    nomeCompleto: string;
    email: string;
    cpf: string;
    dataNascimento: string;
    senha: string;
}

/** AtualizarUsuarioRequestDTO — PATCH: só os campos informados são alterados (a senha não é editável aqui). */
export type AtualizarUsuarioRequest = Partial<Omit<CadastrarUsuarioRequest, 'senha'>>;

/** SenhaRedefinidaDTO — a nova senha em texto puro, que o back-end devolve apenas nesta resposta. */
export interface SenhaRedefinida {
    novaSenha: string;
}
