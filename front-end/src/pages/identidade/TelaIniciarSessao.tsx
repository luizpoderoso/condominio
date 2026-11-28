import { useState, type FormEvent } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { ArrowLeft, ArrowRight, Info, Building2, LogIn, ShieldAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { ErroServico, mensagemDeErro } from "@/services/api";
import { ROTULO_PERFIL, type Perfil, type PreAutenticacao } from "@/services/identidade/tipos";

/**
 * Iniciar Sessão, em duas etapas:
 * 1. e-mail e senha → o back-end devolve um token de pré-autenticação e os papéis do usuário;
 * 2. escolha do papel → o back-end devolve o token de acesso.
 */
export default function TelaIniciarSessao() {
  const { sessao, autenticar, selecionarPerfil, avisoLogin } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const destino = (location.state as { destino?: string } | null)?.destino ?? "/";

  const [email, setEmail] = useState("");
  const [senha, setSenha] = useState("");
  const [preAutenticacao, setPreAutenticacao] = useState<PreAutenticacao | null>(null);
  const [papel, setPapel] = useState<Perfil | "">("");
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);

  if (sessao) return <Navigate to={destino} replace />;

  function voltarParaCredenciais(mensagem = "") {
    setPreAutenticacao(null);
    setPapel("");
    setSenha("");
    setErro(mensagem);
  }

  async function enviarCredenciais(evento: FormEvent) {
    evento.preventDefault();
    setErro("");
    setEnviando(true);
    try {
      const pre = await autenticar({ email: email.trim(), senha });
      setPreAutenticacao(pre);
      // Com um único papel, ele já vem selecionado
      setPapel(pre.papeis.length === 1 ? pre.papeis[0] : "");
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  async function enviarPerfil(evento: FormEvent) {
    evento.preventDefault();
    if (!preAutenticacao) return;
    if (!papel) {
      setErro("Selecione um perfil para continuar.");
      return;
    }
    setErro("");
    setEnviando(true);
    try {
      await selecionarPerfil(preAutenticacao.preAuthToken, papel);
      navigate(destino, { replace: true });
    } catch (e) {
      // Pré-autenticação expirada: volta para a etapa 1
      if (e instanceof ErroServico && e.status === 401) voltarParaCredenciais(e.message);
      else setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  const alertaDeErro = erro && (
    <Alert variant="destructive">
      <ShieldAlert className="size-4" />
      <AlertDescription>{erro}</AlertDescription>
    </Alert>
  );

  return (
    <main className="grid min-h-screen place-items-center bg-background px-4">
      <Card className="w-full max-w-sm">
        <CardHeader className="items-center text-center">
          <div className="mb-2 grid size-12 place-items-center rounded-xl bg-primary text-primary-foreground"><Building2 size={26} /></div>
          <CardTitle className="text-xl">Gestão de Condomínio</CardTitle>
          <CardDescription>
            {preAutenticacao ? "Escolha com qual perfil deseja entrar." : "Entre com seu e-mail e senha."}
          </CardDescription>
        </CardHeader>
        <CardContent>
          {avisoLogin && (
            <Alert className="mb-4">
              <Info className="size-4" />
              <AlertDescription>{avisoLogin}</AlertDescription>
            </Alert>
          )}
          {!preAutenticacao ? (
            <form className="space-y-4" onSubmit={enviarCredenciais}>
              <div className="space-y-2">
                <Label htmlFor="email">E-mail</Label>
                <Input id="email" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
              </div>
              <div className="space-y-2">
                <Label htmlFor="senha">Senha</Label>
                <Input id="senha" type="password" autoComplete="current-password" required value={senha} onChange={(e) => setSenha(e.target.value)} />
              </div>
              {alertaDeErro}
              <Button type="submit" className="w-full" disabled={enviando}>
                {enviando ? "Verificando…" : "Continuar"}<ArrowRight />
              </Button>
            </form>
          ) : (
            <form className="space-y-4" onSubmit={enviarPerfil}>
              <p className="truncate text-center text-sm text-muted-foreground">{email.trim()}</p>
              <div className="space-y-2">
                <Label htmlFor="papel">Perfil</Label>
                <NativeSelect
                  id="papel"
                  required
                  value={papel}
                  onChange={(e) => setPapel(e.target.value as Perfil)}
                >
                  <option value="" disabled>Selecione seu perfil...</option>
                  {preAutenticacao.papeis.map((perfil) => (
                    <option key={perfil} value={perfil}>
                      {ROTULO_PERFIL[perfil]}
                    </option>
                  ))}
                </NativeSelect>
              </div>
              {alertaDeErro}
              <Button type="submit" className="w-full" disabled={enviando}>
                <LogIn />{enviando ? "Entrando…" : "Entrar"}
              </Button>
              <Button type="button" variant="ghost" className="w-full" disabled={enviando} onClick={() => voltarParaCredenciais()}>
                <ArrowLeft />Voltar
              </Button>
            </form>
          )}
        </CardContent>
      </Card>
    </main>
  );
}
