import { useState } from "react";
import { CircleCheck, Copy, KeyRound } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { mensagemDeErro } from "@/services/api";
import { redefinirSenhaDoUsuario } from "@/services/identidade/usuariosService";
import type { Usuario } from "@/services/identidade/tipos";

interface Props {
  usuario: Usuario | null;
  aoFechar: () => void;
  aoRedefinir: () => void;
}

export function TelaRedefinirSenhaDoUsuario({ usuario, aoFechar, aoRedefinir }: Props) {
  const [novaSenha, setNovaSenha] = useState(""); // só existe na memória enquanto o diálogo está aberto
  const [senhaCopiada, setSenhaCopiada] = useState(false);
  const [erroRedefinicao, setErroRedefinicao] = useState("");
  const [enviandoRedefinicao, setEnviandoRedefinicao] = useState(false);

  /** Descarta a senha: depois de fechar o diálogo ela não pode mais ser vista. */
  function fecharRedefinicao() {
    if (enviandoRedefinicao) return;
    aoFechar();
    setNovaSenha("");
    setSenhaCopiada(false);
    setErroRedefinicao("");
  }

  async function confirmarRedefinicao() {
    if (!usuario) return;
    setEnviandoRedefinicao(true);
    setErroRedefinicao("");
    try {
      const resposta = await redefinirSenhaDoUsuario(usuario.id);
      setNovaSenha(resposta.novaSenha);
      aoRedefinir();
    } catch (e) {
      setErroRedefinicao(mensagemDeErro(e));
    } finally {
      setEnviandoRedefinicao(false);
    }
  }

  async function copiarSenha() {
    try {
      await navigator.clipboard.writeText(novaSenha);
      setErroRedefinicao("");
      setSenhaCopiada(true);
    } catch {
      setErroRedefinicao("Não foi possível copiar. Anote a senha antes de concluir.");
    }
  }

  return (
    <Dialog open={Boolean(usuario)} onOpenChange={(aberto) => { if (!aberto) fecharRedefinicao(); }}>
      {/* Com a senha na tela, clique fora e Esc não fecham: ela só aparece uma vez */}
      <DialogContent
        onInteractOutside={(e) => { if (novaSenha) e.preventDefault(); }}
        onEscapeKeyDown={(e) => { if (novaSenha) e.preventDefault(); }}>
        <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><KeyRound size={22} /></div>
        {novaSenha ? (
          <>
            <DialogTitle>Senha redefinida</DialogTitle>
            <DialogDescription>
              Repasse a nova senha a {usuario?.nomeCompleto}. Ela não será exibida novamente, e as sessões ativas dessa conta foram encerradas.
            </DialogDescription>
            <div className="flex items-center justify-between gap-3 rounded-lg border bg-muted p-3">
              <code aria-label="Nova senha" className="select-all break-all font-mono text-lg tracking-wide">{novaSenha}</code>
              <Button variant="outline" size="sm" onClick={copiarSenha}>
                {senhaCopiada ? <CircleCheck /> : <Copy />}{senhaCopiada ? "Copiada" : "Copiar"}
              </Button>
            </div>
            {erroRedefinicao && <p role="alert" className="text-sm text-destructive">{erroRedefinicao}</p>}
            <DialogFooter className="gap-2">
              <Button onClick={fecharRedefinicao}>Concluir</Button>
            </DialogFooter>
          </>
        ) : (
          <>
            <DialogTitle>Redefinir senha?</DialogTitle>
            <DialogDescription>
              {usuario && <>{usuario.nomeCompleto} perderá a senha atual, e as sessões ativas dessa conta serão encerradas. Uma nova senha aleatória será exibida uma única vez para você repassá-la.</>}
            </DialogDescription>
            {erroRedefinicao && <p role="alert" className="text-sm text-destructive">{erroRedefinicao}</p>}
            <DialogFooter className="gap-2">
              <Button variant="outline" onClick={fecharRedefinicao} disabled={enviandoRedefinicao}>Voltar</Button>
              <Button onClick={confirmarRedefinicao} disabled={enviandoRedefinicao}>
                <KeyRound />{enviandoRedefinicao ? "Redefinindo…" : "Confirmar redefinição"}
              </Button>
            </DialogFooter>
          </>
        )}
      </DialogContent>
    </Dialog>
  );
}
