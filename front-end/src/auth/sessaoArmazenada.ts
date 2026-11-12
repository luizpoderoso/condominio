import type { Sessao } from '@/services/identidade/tipos';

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

// ---------- aviso de sessão expirada (RNF04) ----------

type Ouvinte = () => void;
const ouvintes = new Set<Ouvinte>();

/** O AuthProvider se inscreve aqui para voltar ao login quando a API responder 401. */
export function aoExpirarSessao(ouvinte: Ouvinte): () => void {
    ouvintes.add(ouvinte);
    return () => ouvintes.delete(ouvinte);
}

export function notificarSessaoExpirada() {
    salvarSessao(null);
    ouvintes.forEach((ouvinte) => ouvinte());
}
