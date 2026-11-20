import type { Sessao, SessaoAutorizada, UsuarioAutenticado } from '@/services/identidade/tipos';

/**
 * Guarda a sessão no localStorage para ela sobreviver a um recarregamento da página.
 * O cliente HTTP (services/api.ts) lê daqui o token e o perfil de cada requisição,
 * e o AuthProvider usa daqui o estado inicial.
 */
const CHAVE = 'condominio.sessao';

export function lerSessao(): Sessao | null {
    try {
        const salvo = localStorage.getItem(CHAVE);
        return salvo ? (JSON.parse(salvo) as Sessao) : null;
    } catch {
        return null;
    }
}

export function salvarSessao(sessao: Sessao | null) {
    if (sessao) localStorage.setItem(CHAVE, JSON.stringify(sessao));
    else localStorage.removeItem(CHAVE);
}

// ---------- expiração do token ----------

/** Mensagem mostrada no login quando a sessão expira. */
export const MENSAGEM_SESSAO_EXPIRADA = 'Sua sessão expirou. Entre novamente.';

/** Margem para relógios levemente dessincronizados: o token é tratado como expirado um pouco antes. */
const FOLGA_MS = 5_000;

/** Lê o payload do JWT (base64url) sem bibliotecas extras. Lança erro se o token não for um JWT. */
export function decodificarJwt(token: string): Record<string, unknown> {
    const base64Url = token.split('.')[1];
    const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
    const jsonPayload = decodeURIComponent(
        atob(base64).split('').map((caractere) => '%' + ('00' + caractere.charCodeAt(0).toString(16)).slice(-2)).join(''),
    );
    return JSON.parse(jsonPayload) as Record<string, unknown>;
}

/** Monta a sessão local a partir da resposta do back-end, lendo os dados do usuário dos claims do JWT. */
export function montarSessao(autorizada: SessaoAutorizada): Sessao {
    const payload = decodificarJwt(autorizada.token);
    const usuario = {
        id: payload.sub,
        nomeCompleto: payload.nomeCompleto,
        email: payload.email,
        cpf: payload.cpf,
        dataNascimento: payload.dataNascimento,
    } as UsuarioAutenticado;
    return { ...autorizada, usuario, perfilAtivo: autorizada.papel };
}

/** Instante (em ms) em que o token expira, já descontada a folga; null se o token não puder ser lido. */
export function expiracaoDoToken(token: string): number | null {
    try {
        const { exp } = decodificarJwt(token);
        return typeof exp === 'number' ? exp * 1000 - FOLGA_MS : null;
    } catch {
        return null;
    }
}

/** true se o token já expirou. Token ilegível conta como não expirado: quem decide é o servidor. */
export function tokenExpirado(token: string, agora = Date.now()): boolean {
    const expiracao = expiracaoDoToken(token);
    return expiracao !== null && agora >= expiracao;
}

// ---------- avisos de sessão expirada e renovada ----------

type Ouvinte = () => void;
const ouvintes = new Set<Ouvinte>();

/** O AuthProvider se inscreve aqui para voltar ao login quando a sessão não puder mais ser renovada. */
export function aoExpirarSessao(ouvinte: Ouvinte): () => void {
    ouvintes.add(ouvinte);
    return () => ouvintes.delete(ouvinte);
}

export function notificarSessaoExpirada() {
    salvarSessao(null);
    ouvintes.forEach((ouvinte) => ouvinte());
}

type OuvinteRenovacao = (sessao: Sessao) => void;
const ouvintesRenovacao = new Set<OuvinteRenovacao>();

/** O AuthProvider se inscreve aqui para receber a sessão nova depois de um refresh feito pelo cliente HTTP. */
export function aoRenovarSessao(ouvinte: OuvinteRenovacao): () => void {
    ouvintesRenovacao.add(ouvinte);
    return () => ouvintesRenovacao.delete(ouvinte);
}

export function notificarSessaoRenovada(sessao: Sessao) {
    salvarSessao(sessao);
    ouvintesRenovacao.forEach((ouvinte) => ouvinte(sessao));
}
