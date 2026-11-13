import { useState, type FormEvent } from "react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { Building2, Info, LogIn, ShieldAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { mensagemDeErro } from "@/services/api";
import { ROTULO_PERFIL, type Perfil } from "@/services/identidade/tipos";

/** UC01 — Iniciar Sessão: formulário de e-mail, senha e papel. */
export default function LoginPage() {
  const { sessao, avisoLogin, entrar } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const destino = (location.state as { destino?: string } | null)?.destino ?? "/";

  const [email, setEmail] = useState("");
  const [senha, setSenha] = useState("");
  const [papel, setPapel] = useState<Perfil | "">("");
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);

  if (sessao) return <Navigate to={destino} replace />;

  async function enviar(evento: FormEvent) {
    evento.preventDefault();
    if (!papel) {
      setErro("Selecione um perfil para continuar.");
      return;
    }
    setErro("");
    setEnviando(true);
    try {
      await entrar({ email: email.trim(), senha, papel });
      navigate(destino, { replace: true });
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <main className="grid min-h-screen place-items-center bg-background px-4">
      <Card className="w-full max-w-sm">
        <CardHeader className="items-center text-center">
          <div className="mb-2 grid size-12 place-items-center rounded-xl bg-primary text-primary-foreground"><Building2 size={26} /></div>
          <CardTitle className="text-xl">Gestão de Condomínio</CardTitle>
          <CardDescription>Entre com seu e-mail, senha e perfil.</CardDescription>
        </CardHeader>
        <CardContent>
          {avisoLogin && (
            <Alert className="mb-4">
              <Info className="size-4" />
              <AlertDescription>{avisoLogin}</AlertDescription>
            </Alert>
          )}
          <form className="space-y-4" onSubmit={enviar}>
            <div className="space-y-2">
              <Label htmlFor="email">E-mail</Label>
              <Input id="email" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="senha">Senha</Label>
              <Input id="senha" type="password" autoComplete="current-password" required value={senha} onChange={(e) => setSenha(e.target.value)} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="papel">Perfil</Label>
              <NativeSelect
                id="papel"
                required
                value={papel}
                onChange={(e) => setPapel(e.target.value as Perfil)}
              >
                <option value="" disabled>Selecione seu perfil...</option>
                {Object.entries(ROTULO_PERFIL).map(([chave, rotulo]) => (
                  <option key={chave} value={chave}>
                    {rotulo}
                  </option>
                ))}
              </NativeSelect>
            </div>
            {erro && (
              <Alert variant="destructive">
                <ShieldAlert className="size-4" />
                <AlertDescription>{erro}</AlertDescription>
              </Alert>
            )}
            <Button type="submit" className="w-full" disabled={enviando}>
              <LogIn />{enviando ? "Entrando…" : "Entrar"}
            </Button>
          </form>
        </CardContent>
      </Card>
    </main>
  );
}
