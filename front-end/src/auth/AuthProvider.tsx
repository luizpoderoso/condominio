import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { encerrarSessao, iniciarSessao, selecionarPapel, inativarPropriaConta } from "@/services/identidade/authService";
import { atualizarMeuPerfil } from "@/services/identidade/perfilService";
import type { AtualizarDadosCadastraisRequest, LoginRequest, Perfil, PreAutenticacao, Sessao } from "@/services/identidade/tipos";
import { aoExpirarSessao, aoRenovarSessao, lerSessao, MENSAGEM_SESSAO_EXPIRADA, montarSessao, salvarSessao } from "./sessaoArmazenada";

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

export function AuthProvider({ children }: { children: ReactNode }) {
  // Mesmo com o token de acesso vencido, a sessão continua: a próxima requisição a renova com o refresh token
  const [sessao, setSessao] = useState<Sessao | null>(lerSessao);
  const [avisoLogin, setAvisoLogin] = useState<string | null>(null);

  function atualizar(nova: Sessao | null) {
    salvarSessao(nova);
    setSessao(nova);
    if (nova) setAvisoLogin(null);
  }

  useEffect(() => {
    const cancelarExpiracao = aoExpirarSessao(() => {
      setSessao(null);
      setAvisoLogin(MENSAGEM_SESSAO_EXPIRADA);
    });
    const cancelarRenovacao = aoRenovarSessao(setSessao);
    return () => {
      cancelarExpiracao();
      cancelarRenovacao();
    };
  }, []);

  function autenticar(credenciais: LoginRequest) {
    // Devolve o token de pré-autenticação e os papéis; nada é guardado até a etapa 2
    return iniciarSessao(credenciais);
  }

  async function selecionarPerfil(preAuthToken: string, papel: Perfil) {
    // Troca o pré-auth pelo token de acesso e monta a sessão com os dados dos claims do JWT
    const nova = montarSessao(await selecionarPapel({ preAuthToken, papel }));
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
    // O JWT continua com os claims antigos até a próxima renovação; a tela usa os dados da sessão local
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