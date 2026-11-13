import { useState } from "react";
import { TriangleAlert, UserRoundX } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { formatarCpf, iniciais } from "@/lib/utils";
import { mensagemDeErro } from "@/services/api";
import { ROTULO_PERFIL } from "@/services/identidade/tipos";

/** Minha conta: dados do usuário logado e inativação da própria conta. */
export default function MinhaContaPage() {
  const { sessao, perfilAtivo, inativarConta } = useAuth();
  const [confirmando, setConfirmando] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");

  if (!sessao || !perfilAtivo) return null; // as rotas já garantem sessão e perfil
  const { nomeCompleto, email, cpf } = sessao.usuario;

  function abrirConfirmacao() {
    setErro("");
    setConfirmando(true);
  }

  async function confirmarInativacao() {
    setErro("");
    setEnviando(true);
    try {
      await inativarConta(); // no sucesso a sessão é encerrada e as rotas levam ao login
    } catch (e) {
      setErro(mensagemDeErro(e));
      setEnviando(false);
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-semibold">Minha conta</h1>
        <p className="text-sm text-muted-foreground">Seus dados de acesso ao sistema.</p>
      </div>

      <Card>
        <CardHeader className="flex-row items-center gap-4 space-y-0">
          <div className="grid size-12 shrink-0 place-items-center rounded-full bg-secondary text-base font-semibold text-secondary-foreground">
            {iniciais(nomeCompleto)}
          </div>
          <div className="min-w-0 space-y-1.5">
            <CardTitle className="truncate text-lg">{nomeCompleto}</CardTitle>
            <Badge>{ROTULO_PERFIL[perfilAtivo]}</Badge>
          </div>
        </CardHeader>
        <CardContent>
          <dl className="grid gap-4 border-t border-border pt-6 sm:grid-cols-2">
            <div className="space-y-1">
              <dt className="text-xs font-medium text-muted-foreground">E-mail</dt>
              <dd className="break-all text-sm">{email}</dd>
            </div>
            <div className="space-y-1">
              <dt className="text-xs font-medium text-muted-foreground">CPF</dt>
              <dd className="text-sm">{formatarCpf(cpf)}</dd>
            </div>
          </dl>
        </CardContent>
      </Card>

      <Card className="border-destructive/40">
        <CardHeader>
          <CardTitle className="text-destructive">Inativar conta</CardTitle>
          <CardDescription>
            Sua conta deixa de ter acesso ao sistema e todas as sessões abertas são encerradas.
            Só é possível inativar a conta se não houver pendências financeiras.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <Button variant="outline" className="text-destructive" onClick={abrirConfirmacao}>
            <UserRoundX />Inativar minha conta
          </Button>
        </CardContent>
      </Card>

      <Dialog open={confirmando} onOpenChange={(aberto) => { if (!aberto && !enviando) setConfirmando(false); }}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Inativar sua conta?</DialogTitle>
          <DialogDescription>
            Você será desconectado agora e não conseguirá mais entrar no sistema com o e-mail {email}.
            Para reativar a conta, será preciso procurar a administração do condomínio.
          </DialogDescription>
          {erro && <p role="alert" className="text-sm text-destructive">{erro}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setConfirmando(false)} disabled={enviando}>Voltar</Button>
            <Button variant="destructive" onClick={confirmarInativacao} disabled={enviando}>
              <UserRoundX />{enviando ? "Inativando…" : "Confirmar inativação"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
