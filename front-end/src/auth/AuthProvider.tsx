import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { encerrarSessao, iniciarSessao, selecionarPapel, inativarPropriaConta } from "@/services/identidade/authService";
import { atualizarMeuPerfil } from "@/services/identidade/perfilService";
import type { AtualizarDadosCadastraisRequest, LoginRequest, Perfil, PreAutenticacao, Sessao, UsuarioAutenticado } from "@/services/identidade/tipos";
import {
  aoExpirarSessao,
  decodificarJwt,
  expiracaoDoToken,
  lerSessao,
  MENSAGEM_SESSAO_EXPIRADA,
  notificarSessaoExpirada,
  salvarSessao,
  tokenExpirado,
} from "./sessaoArmazenada";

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

/** Maior atraso aceito pelo setTimeout (~24,8 dias); acima disso ele dispara na hora. */
const MAIOR_ATRASO_MS = 2 ** 31 - 1;

/** Sessão salva no navegador, se o token ainda for válido. */
function sessaoSalvaValida(): Sessao | null {
  const salva = lerSessao();
  return salva && !tokenExpirado(salva.token) ? salva : null;
}

/** Havia uma sessão salva, mas o token expirou enquanto a aplicação estava fechada. */
function sessaoSalvaExpirou(): boolean {
  const salva = lerSessao();
  return salva !== null && tokenExpirado(salva.token);
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [sessao, setSessao] = useState<Sessao | null>(sessaoSalvaValida);
  const [avisoLogin, setAvisoLogin] = useState<string | null>(() => (sessaoSalvaExpirou() ? MENSAGEM_SESSAO_EXPIRADA : null));

  function atualizar(nova: Sessao | null) {
    salvarSessao(nova);
    setSessao(nova);
    if (nova) setAvisoLogin(null);
  }

  useEffect(() => {
    // Sessão expirada enquanto a aplicação estava fechada: some do navegador
    if (sessaoSalvaExpirou()) salvarSessao(null);

    return aoExpirarSessao(() => {
      setSessao(null);
      setAvisoLogin(MENSAGEM_SESSAO_EXPIRADA);
    });
  }, []);

  // Encerra a sessão no instante em que o token expira, sem esperar a próxima requisição
  useEffect(() => {
    if (!sessao) return;
    const expiracao = expiracaoDoToken(sessao.token);
    if (expiracao === null) return;

    const atraso = Math.min(Math.max(expiracao - Date.now(), 0), MAIOR_ATRASO_MS);
    const timer = setTimeout(() => {
      if (tokenExpirado(sessao.token)) notificarSessaoExpirada();
    }, atraso);
    return () => clearTimeout(timer);
  }, [sessao]);

  function autenticar(credenciais: LoginRequest) {
    // Devolve o token de pré-autenticação e os papéis; nada é guardado até a etapa 2
    return iniciarSessao(credenciais);
  }

  async function selecionarPerfil(preAuthToken: string, papel: Perfil) {
    // 1. Troca o pré-auth pelo token de acesso (token, refreshToken e papel)
    const autorizada = await selecionarPapel({ preAuthToken, papel });

    // 2. Abre o token para extrair os dados do usuário que colocamos nos claims
    const payload = decodificarJwt(autorizada.token);

    const usuario = {
      id: payload.sub,
      nomeCompleto: payload.nomeCompleto,
      email: payload.email,
      cpf: payload.cpf,
      dataNascimento: payload.dataNascimento,
    } as UsuarioAutenticado;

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