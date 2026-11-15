import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { encerrarSessao, iniciarSessao, selecionarPapel, inativarPropriaConta } from "@/services/identidade/authService";
import { atualizarMeuPerfil } from "@/services/identidade/perfilService";
import type { AtualizarDadosCadastraisRequest, LoginRequest, Perfil, PreAutenticacao, Sessao, UsuarioAutenticado } from "@/services/identidade/tipos";
import { aoExpirarSessao, lerSessao, salvarSessao } from "./sessaoArmazenada";

type Contexto = {
  avisoLogin: string | null;
  sessao: Sessao | null;
  perfilAtivo: Perfil | null;
  autenticar: (credenciais: LoginRequest) => Promise<PreAutenticacao>;
  selecionarPerfil: (preAuthToken: string, papel: Perfil) => Promise<Sessao>;
  sair: () => Promise<void>;
  /** Inativa a própria conta; em caso de sucesso encerra a sessão local (o servidor já revogou as sessões). */
  inativarConta: () => Promise<void>;
  /** Atualiza os dados cadastrais do usuário logado e reflete a resposta na sessão local. */
  atualizarDadosCadastrais: (dados: AtualizarDadosCadastraisRequest) => Promise<void>;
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
  const [avisoLogin, setAvisoLogin] = useState<string | null>(null);

  function atualizar(nova: Sessao | null) {
    salvarSessao(nova);
    setSessao(nova);
    if (nova) setAvisoLogin(null);
  }

  useEffect(() => aoExpirarSessao(() => setSessao(null)), []);

  function autenticar(credenciais: LoginRequest) {
    // Devolve o token de pré-autenticação e os papéis; nada é guardado até a etapa 2
    return iniciarSessao(credenciais);
  }

  async function selecionarPerfil(preAuthToken: string, papel: Perfil) {
    // 1. Troca o pré-auth pelo token de acesso (token, refreshToken e papel)
    const autorizada = await selecionarPapel({ preAuthToken, papel });

    // 2. Abre o token para extrair os dados do usuário que colocamos nos claims
    const payload = decodificarJwt(autorizada.token);

    const usuario: UsuarioAutenticado = {
      id: payload.sub,
      nomeCompleto: payload.nomeCompleto,
      email: payload.email,
      cpf: payload.cpf,
      dataNascimento: payload.dataNascimento,
    };

    // 3. Monta a sessão local
    const nova: Sessao = {
      ...autorizada,
      usuario,
      perfilAtivo: autorizada.papel,
    };

    atualizar(nova);
    return nova;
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

  async function inativarConta() {
    await inativarPropriaConta(); // se falhar, o erro sobe para a tela e a sessão continua
    setAvisoLogin("Sua conta foi inativada. Para voltar a usar o sistema, procure a administração do condomínio.");
    atualizar(null);
  }

  async function atualizarDadosCadastrais(dados: AtualizarDadosCadastraisRequest) {
    const usuario = await atualizarMeuPerfil(dados); // se falhar, o erro sobe para a tela
    // O JWT continua com os claims antigos até o próximo login; a tela usa os dados da sessão local
    const atual = lerSessao();
    if (!atual) return;
    atualizar({
      ...atual,
      usuario: {
        id: usuario.id,
        nomeCompleto: usuario.nomeCompleto,
        email: usuario.email,
        cpf: usuario.cpf,
        dataNascimento: usuario.dataNascimento,
      },
    });
  }

  return (
    <Context.Provider value={{ sessao, perfilAtivo: sessao?.perfilAtivo ?? null, autenticar, selecionarPerfil, sair, avisoLogin, inativarConta, atualizarDadosCadastrais }}>
      {children}
    </Context.Provider>
  );
}

export function useAuth() {
  const context = useContext(Context);
  if (!context) throw new Error("useAuth precisa estar dentro de AuthProvider.");
  return context;
}