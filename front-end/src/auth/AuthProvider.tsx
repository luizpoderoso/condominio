import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { encerrarSessao, iniciarSessao } from "@/services/identidade/authService";
import type { LoginRequest, Perfil, Sessao, UsuarioAutenticado } from "@/services/identidade/tipos";
import { aoExpirarSessao, lerSessao, salvarSessao } from "./sessaoArmazenada";

type Contexto = {
  sessao: Sessao | null;
  perfilAtivo: Perfil | null;
  entrar: (credenciais: LoginRequest) => Promise<Sessao>;
  selecionarPerfil: (perfil: Perfil) => void;
  sair: () => Promise<void>;
};

const Context = createContext<Contexto | null>(null);

// Utilitário para ler a base64 do JWT sem precisar instalar bibliotecas extras
function decodificarJwt(token: string) {
  const base64Url = token.split('.')[1];
  const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
  const jsonPayload = decodeURIComponent(
    atob(base64).split('').map(c => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2)).join('')
  );
  return JSON.parse(jsonPayload);
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessao, setSessao] = useState<Sessao | null>(lerSessao);

  function atualizar(nova: Sessao | null) {
    salvarSessao(nova);
    setSessao(nova);
  }

  useEffect(() => aoExpirarSessao(() => setSessao(null)), []);

  async function entrar(credenciais: LoginRequest) {
    // 1. Chama o back-end (que devolve token e papeis)
    const autorizada = await iniciarSessao(credenciais);
    
    // 2. Abre o token para extrair os dados do usuário que colocamos nos claims
    const payload = decodificarJwt(autorizada.token);
    
    const usuario: UsuarioAutenticado = {
      id: payload.sub,
      nomeCompleto: payload.nomeCompleto,
      email: payload.email,
      cpf: payload.cpf
    };

    // 3. Monta a sessão local
    const nova: Sessao = { 
      ...autorizada, 
      usuario, 
      perfilAtivo: autorizada.papeis.length === 1 ? autorizada.papeis[0] : null 
    };
    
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
      // Falha silenciosa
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