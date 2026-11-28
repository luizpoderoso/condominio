import { useState, type FormEvent } from "react";
import { Pencil } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { dataDeHoje } from "@/lib/datas";
import { MIN_SENHA } from "@/lib/senha";
import { mensagemDeErro } from "@/services/api";
import type { AtualizarDadosCadastraisRequest, UsuarioAutenticado } from "@/services/identidade/tipos";

/** Atualização dos dados cadastrais do usuário logado. Só os campos alterados são enviados. */
export function TelaAtualizarDadosCadastrais({ aoAbrir, aoSalvar }: { aoAbrir: () => void; aoSalvar: () => void }) {
  const { sessao } = useAuth();
  const [editando, setEditando] = useState(false);
  if (!sessao) return null;

  function abrir() {
    aoAbrir();
    setEditando(true);
  }

  function salvo() {
    setEditando(false);
    aoSalvar();
  }

  return (
    <>
      <Button variant="outline" onClick={abrir}>
        <Pencil />Editar dados
      </Button>
      {editando && <DialogoEditarDados usuario={sessao.usuario} aoFechar={() => setEditando(false)} aoSalvar={salvo} />}
    </>
  );
}

function DialogoEditarDados({ usuario, aoFechar, aoSalvar }: {
  usuario: UsuarioAutenticado;
  aoFechar: () => void;
  aoSalvar: () => void;
}) {
  const { atualizarDadosCadastrais } = useAuth();
  const [nomeCompleto, setNomeCompleto] = useState(usuario.nomeCompleto);
  const [cpf, setCpf] = useState("");
  const [dataNascimento, setDataNascimento] = useState("");
  const [email, setEmail] = useState(usuario.email);
  const [novaSenha, setNovaSenha] = useState("");
  const [confirmacaoSenha, setConfirmacaoSenha] = useState("");
  const [senhaAtual, setSenhaAtual] = useState("");
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);

  /** Monta o corpo só com o que mudou; campo ausente o back-end mantém como está. */
  function montarAlteracoes(): AtualizarDadosCadastraisRequest {
    const alteracoes: AtualizarDadosCadastraisRequest = { senhaAtual };
    const nome = nomeCompleto.trim();
    const digitosCpf = cpf.replace(/\D/g, "");
    const emailNormalizado = email.trim().toLowerCase();

    if (nome && nome !== usuario.nomeCompleto) alteracoes.nomeCompleto = nome;
    if (digitosCpf) alteracoes.cpf = digitosCpf;
    if (dataNascimento) alteracoes.dataNascimento = dataNascimento;
    if (emailNormalizado && emailNormalizado !== usuario.email.toLowerCase()) alteracoes.email = emailNormalizado;
    if (novaSenha) alteracoes.novaSenha = novaSenha;
    return alteracoes;
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault();
    setErro("");

    if (novaSenha && novaSenha.length < MIN_SENHA) {
      setErro(`A nova senha deve ter no mínimo ${MIN_SENHA} caracteres.`);
      return;
    }
    if (novaSenha !== confirmacaoSenha) {
      setErro("A confirmação não confere com a nova senha.");
      return;
    }
    if (!senhaAtual) {
      setErro("Informe sua senha atual para confirmar as mudanças.");
      return;
    }
    const alteracoes = montarAlteracoes();
    if (Object.keys(alteracoes).length === 1) {
      setErro("Nenhuma alteração para salvar.");
      return;
    }

    setEnviando(true);
    try {
      await atualizarDadosCadastrais(alteracoes);
      aoSalvar();
    } catch (e) {
      setErro(mensagemDeErro(e));
      setEnviando(false);
    }
  }

  return (
    <Dialog open onOpenChange={(aberto) => { if (!aberto && !enviando) aoFechar(); }}>
      <DialogContent>
        <DialogTitle>Editar dados cadastrais</DialogTitle>
        <DialogDescription>
          Altere só o que precisar. CPF e data de nascimento só são alterados se preenchidos. Para salvar, confirme com sua senha atual.
        </DialogDescription>
        <form onSubmit={salvar} className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="nome-completo">Nome completo</Label>
            <Input id="nome-completo" maxLength={120} autoComplete="name" value={nomeCompleto} onChange={(e) => setNomeCompleto(e.target.value)} />
          </div>
          <div className="grid gap-4 sm:grid-cols-2">
            <div className="space-y-2">
              <Label htmlFor="cpf">CPF</Label>
              <Input id="cpf" inputMode="numeric" maxLength={14} value={cpf} onChange={(e) => setCpf(e.target.value)} />
            </div>
            <div className="space-y-2">
              <Label htmlFor="data-nascimento">Data de nascimento</Label>
              <Input id="data-nascimento" type="date" max={dataDeHoje()} value={dataNascimento} onChange={(e) => setDataNascimento(e.target.value)} />
            </div>
          </div>
          <div className="space-y-2">
            <Label htmlFor="email-perfil">E-mail</Label>
            <Input id="email-perfil" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} />
          </div>

          <fieldset className="space-y-4 border-t border-border pt-4">
            <legend className="sr-only">Alterar senha</legend>
            <p className="text-xs text-muted-foreground">Deixe em branco para manter a senha atual.</p>
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="nova-senha">Nova senha</Label>
                <Input id="nova-senha" type="password" autoComplete="new-password" value={novaSenha} onChange={(e) => setNovaSenha(e.target.value)} />
              </div>
              <div className="space-y-2">
                <Label htmlFor="confirmacao-senha">Confirmar nova senha</Label>
                <Input id="confirmacao-senha" type="password" autoComplete="new-password" value={confirmacaoSenha} onChange={(e) => setConfirmacaoSenha(e.target.value)} />
              </div>
            </div>
          </fieldset>

          <div className="space-y-2 border-t border-border pt-4">
            <Label htmlFor="senha-atual">Senha atual</Label>
            <Input id="senha-atual" type="password" autoComplete="current-password" value={senhaAtual} onChange={(e) => setSenhaAtual(e.target.value)} />
          </div>

          {erro && <p role="alert" className="text-sm text-destructive">{erro}</p>}
          <DialogFooter className="gap-2">
            <Button type="button" variant="outline" onClick={aoFechar} disabled={enviando}>Cancelar</Button>
            <Button type="submit" disabled={enviando}>{enviando ? "Salvando…" : "Salvar alterações"}</Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
