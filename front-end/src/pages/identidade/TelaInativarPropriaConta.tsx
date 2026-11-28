import { useState } from "react";
import { TriangleAlert, UserRoundX } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { mensagemDeErro } from "@/services/api";

export function TelaInativarPropriaConta() {
  const { sessao, inativarConta } = useAuth();
  const [confirmando, setConfirmando] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");

  if (!sessao) return null;
  const { email } = sessao.usuario;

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
    <>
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
        <DialogContent>
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Inativar sua conta?</DialogTitle>
          <DialogDescription>
            Você será desconectado agora e não conseguirá mais entrar no sistema com o e-mail {email}.
            Para reativar a conta, será preciso procurar a administração do condomínio.
            Não é possível inativar a conta com pendências financeiras ou vínculo a uma unidade habitacional.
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
    </>
  );
}
