import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { encerrarSessao, iniciarSessao } from "@/services/identidade/authService";
import type { LoginRequest, Perfil, Sessao } from "@/services/identidade/tipos";
import { aoExpirarSessao, lerSessao, salvarSessao } from "./sessaoArmazenada";

type Contexto = {
  /** Sessão atual, ou `null` se ninguém entrou. */
  sessao: Sessao | null;
  /** Perfil escolhido para esta sessão (atalho para `sessao.perfilAtivo`). */
  perfilAtivo: Perfil | null;
  entrar: (credenciais: LoginRequest) => Promise<Sessao>;
  selecionarPerfil: (perfil: Perfil) => void;
  sair: () => Promise<void>;
};

const Context = createContext<Contexto | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessao, setSessao] = useState<Sessao | null>(lerSessao);

  function atualizar(nova: Sessao | null) {
    salvarSessao(nova);
    setSessao(nova);
  }

  // Se a API responder 401 em qualquer tela, a sessão é descartada e as rotas protegidas mandam para o login
  useEffect(() => aoExpirarSessao(() => setSessao(null)), []);

  async function entrar(credenciais: LoginRequest) {
    const autorizada = await iniciarSessao(credenciais);
    // Com um único papel, não há o que escolher: o perfil já fica selecionado
    const nova: Sessao = { ...autorizada, perfilAtivo: autorizada.papeis.length === 1 ? autorizada.papeis[0] : null };
    atualizar(nova);
    return nova;
  }

  function selecionarPerfil(perfil: Perfil) {
    if (!sessao || !sessao.papeis.includes(perfil)) return;
    atualizar({ ...sessao, perfilAtivo: perfil });
  }

  async function sair() {
    try {
      await encerrarSessao();
    } catch {
      // Mesmo que a API falhe, a sessão local é encerrada
    } finally {
      atualizar(null);
    }
  }

  return (
    <Context.Provider value={{ sessao, perfilAtivo: sessao?.perfilAtivo ?? null, entrar, selecionarPerfil, sair }}>
      {children}
    </Context.Provider>
  );
}

export function useAuth() {
  const context = useContext(Context);
  if (!context) throw new Error("useAuth precisa estar dentro de AuthProvider.");
  return context;
}
