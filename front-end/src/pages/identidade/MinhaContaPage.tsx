import { useState, type FormEvent } from "react";
import { CircleCheck, Pencil, TriangleAlert, UserRoundX } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { dataDeHoje } from "@/lib/datas";
import { formatarCpf, iniciais } from "@/lib/utils";
import { mensagemDeErro } from "@/services/api";
import { ROTULO_PERFIL, type AtualizarDadosCadastraisRequest, type UsuarioAutenticado } from "@/services/identidade/tipos";

/** `AAAA-MM-DD` → `DD/MM/AAAA`. */
function formatarDataNascimento(data: string): string {
  const [ano, mes, dia] = data.split("-");
  return `${dia}/${mes}/${ano}`;
}

/** Minha conta: dados do usuário logado, atualização dos dados cadastrais e inativação da própria conta. */
export default function MinhaContaPage() {
  const { sessao, perfilAtivo, inativarConta } = useAuth();
  const [confirmando, setConfirmando] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");
  const [editando, setEditando] = useState(false);
  const [sucesso, setSucesso] = useState("");

  if (!sessao || !perfilAtivo) return null; // as rotas já garantem sessão e perfil
  const { nomeCompleto, email, cpf, dataNascimento } = sessao.usuario;

  function abrirEdicao() {
    setSucesso("");
    setEditando(true);
  }

  function aoSalvar() {
    setEditando(false);
    setSucesso("Dados atualizados com sucesso.");
  }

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

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}

      <Card>
        <CardHeader className="flex-row flex-wrap items-center gap-4 space-y-0">
          <div className="grid size-12 shrink-0 place-items-center rounded-full bg-secondary text-base font-semibold text-secondary-foreground">
            {iniciais(nomeCompleto)}
          </div>
          <div className="min-w-0 flex-1 space-y-1.5">
            <CardTitle className="truncate text-lg">{nomeCompleto}</CardTitle>
            <Badge>{ROTULO_PERFIL[perfilAtivo]}</Badge>
          </div>
          <Button variant="outline" onClick={abrirEdicao}>
            <Pencil />Editar dados
          </Button>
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
            {dataNascimento && (
              <div className="space-y-1">
                <dt className="text-xs font-medium text-muted-foreground">Data de nascimento</dt>
                <dd className="text-sm">{formatarDataNascimento(dataNascimento)}</dd>
              </div>
            )}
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

      {editando && <DialogoEditarDados usuario={sessao.usuario} aoFechar={() => setEditando(false)} aoSalvar={aoSalvar} />}
    </div>
  );
}

/** Formulário de atualização dos dados cadastrais. Só os campos alterados são enviados. */
function DialogoEditarDados({ usuario, aoFechar, aoSalvar }: {
  usuario: UsuarioAutenticado;
  aoFechar: () => void;
  aoSalvar: () => void;
}) {
  const { atualizarDadosCadastrais } = useAuth();
  const [nomeCompleto, setNomeCompleto] = useState(usuario.nomeCompleto);
  const [cpf, setCpf] = useState(formatarCpf(usuario.cpf));
  const [dataNascimento, setDataNascimento] = useState(usuario.dataNascimento ?? "");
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
    if (digitosCpf && digitosCpf !== usuario.cpf) alteracoes.cpf = digitosCpf;
    if (dataNascimento && dataNascimento !== usuario.dataNascimento) alteracoes.dataNascimento = dataNascimento;
    if (emailNormalizado && emailNormalizado !== usuario.email.toLowerCase()) alteracoes.email = emailNormalizado;
    if (novaSenha) alteracoes.novaSenha = novaSenha;
    return alteracoes;
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault();
    setErro("");

    if (novaSenha && novaSenha.length < 6) {
      setErro("A nova senha deve ter no mínimo 6 caracteres.");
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
      <DialogContent className="max-h-[90vh] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
        <DialogTitle>Editar dados cadastrais</DialogTitle>
        <DialogDescription>
          Altere só o que precisar. Para salvar, confirme com sua senha atual.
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
