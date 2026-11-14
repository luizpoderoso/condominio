import { useEffect, useState } from "react";
import { Ban, CircleCheck, Filter, Search, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { mascararCpf } from "@/lib/cpf";
import { formatarDataNumerica } from "@/lib/datas";
import { iniciais } from "@/lib/utils";
import { mensagemDeErro as mensagem } from "@/services/api";
import { buscarUsuario, inativarUsuario, listarUsuarios } from "@/services/identidade/usuariosService";
import { ROTULO_PERFIL, type StatusUsuario, type Usuario } from "@/services/identidade/tipos";

/**
 * UC — Manter Usuários (listagem, detalhes e inativação).
 * Porteiro, Síndico e Administrador consultam a listagem e os detalhes; só o Administrador inativa.
 * O usuário logado não pode inativar a própria conta por aqui (RF10 — isso é feito em Minha conta).
 */
export default function ManterUsuariosPage() {
  const { sessao, perfilAtivo } = useAuth();
  const podeInativar = perfilAtivo === "ADMINISTRADOR";
  const idLogado = sessao?.usuario.id;

  const [usuarios, setUsuarios] = useState<Usuario[] | null>(null);
  const [filtros, setFiltros] = useState({ busca: "", status: "ATIVO" as StatusUsuario | "" });
  const [recarga, setRecarga] = useState(0); // muda a cada inativação para refazer a consulta
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [detalhando, setDetalhando] = useState(false);
  const [detalhe, setDetalhe] = useState<Usuario | null>(null);
  const [erroDetalhe, setErroDetalhe] = useState("");

  const [inativando, setInativando] = useState<Usuario | null>(null);
  const [erroInativacao, setErroInativacao] = useState("");
  const [enviando, setEnviando] = useState(false);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas enquanto o usuário digita
    listarUsuarios({ busca: filtros.busca.trim(), status: filtros.status || undefined })
      .then((lista) => { if (atual) { setErroLista(""); setUsuarios(lista); } })
      .catch((e) => { if (atual) { setUsuarios(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [filtros, recarga]);

  async function abrirDetalhe(id: string) {
    setDetalhe(null);
    setErroDetalhe("");
    setDetalhando(true);
    try {
      setDetalhe(await buscarUsuario(id));
    } catch (e) {
      setErroDetalhe(mensagem(e));
    }
  }

  /** O usuário logado não inativa a si mesmo por aqui, nem quem já está inativo. */
  const podeInativarUsuario = (u: Usuario) => podeInativar && u.status === "ATIVO" && u.id !== idLogado;

  function abrirInativacao(usuario: Usuario) {
    setDetalhando(false);
    setErroInativacao("");
    setInativando(usuario);
  }

  async function confirmarInativacao() {
    if (!inativando) return;
    setEnviando(true);
    try {
      await inativarUsuario(inativando.id);
      setSucesso(`${inativando.nomeCompleto} foi inativado(a). As sessões ativas dessa conta foram encerradas.`);
      setInativando(null);
      setRecarga((n) => n + 1);
    } catch (e) {
      setErroInativacao(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-widest text-primary">Identidade</p>
        <h1 className="font-display text-3xl font-semibold">Usuários</h1>
        <p className="mt-1 text-sm text-muted-foreground">
          {podeInativar ? "Consulte e inative os usuários do sistema." : "Consulte os usuários do sistema."}
        </p>
      </div>

      <div className="flex flex-wrap items-end gap-4 border-b border-border pb-6">
        <span className="flex items-center gap-2 pb-2 text-sm text-muted-foreground"><Filter size={16} />Filtros</span>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-busca" className="text-xs text-muted-foreground">Nome</Label>
          <div className="relative">
            <Search size={14} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <Input id="filtro-busca" className="w-56 pl-8" placeholder="Ex.: Maria" value={filtros.busca}
              onChange={(e) => setFiltros({ ...filtros, busca: e.target.value })} />
          </div>
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-status" className="text-xs text-muted-foreground">Status</Label>
          <NativeSelect id="filtro-status" className="w-40" value={filtros.status}
            onChange={(e) => setFiltros({ ...filtros, status: e.target.value as StatusUsuario | "" })}>
            <option value="">Todos</option>
            <option value="ATIVO">Ativos</option>
            <option value="INATIVO">Inativos</option>
          </NativeSelect>
        </div>
      </div>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {usuarios && usuarios.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhum usuário encontrado.</p>
      )}

      <ul className="grid gap-3 sm:grid-cols-2" aria-label="Lista de usuários">
        {usuarios?.map((u) => {
          const ehVoce = u.id === idLogado;
          return (
            <li key={u.id}>
              <Card className={u.status === "INATIVO" ? "h-full opacity-70" : "h-full"}>
                <CardContent className="flex h-full flex-col gap-3 p-4 sm:p-5">
                  <div className="flex items-start gap-3">
                    <div className="grid size-10 shrink-0 place-items-center rounded-full bg-secondary text-sm font-semibold text-secondary-foreground">
                      {iniciais(u.nomeCompleto)}
                    </div>
                    <div className="min-w-0">
                      <strong className="block truncate text-base">{u.nomeCompleto}</strong>
                      <span className="block truncate text-sm text-muted-foreground">{u.email}</span>
                    </div>
                  </div>
                  <dl className="grid grid-cols-2 gap-2 text-sm">
                    <div>
                      <dt className="text-xs text-muted-foreground">CPF</dt>
                      <dd>{mascararCpf(u.cpf)}</dd>
                    </div>
                    <div>
                      <dt className="text-xs text-muted-foreground">Nascimento</dt>
                      <dd>{formatarDataNumerica(u.dataNascimento)}</dd>
                    </div>
                  </dl>
                  <div className="flex flex-wrap gap-2">
                    {u.status === "ATIVO"
                      ? <Badge><CircleCheck />Ativo</Badge>
                      : <Badge variant="muted"><Ban />Inativo</Badge>}
                    {ehVoce && <Badge variant="muted">Você</Badge>}
                  </div>
                  <div className="mt-auto flex justify-end gap-2 pt-1">
                    <Button variant="outline" size="sm" onClick={() => abrirDetalhe(u.id)}
                      aria-label={`Ver detalhes de ${u.nomeCompleto}`}>
                      Ver detalhes
                    </Button>
                    {podeInativarUsuario(u) && (
                      <Button variant="outline" size="sm" className="text-destructive" onClick={() => abrirInativacao(u)}
                        aria-label={`Inativar ${u.nomeCompleto}`}>
                        <Ban />Inativar
                      </Button>
                    )}
                  </div>
                </CardContent>
              </Card>
            </li>
          );
        })}
      </ul>

      <Dialog open={detalhando} onOpenChange={setDetalhando}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <DialogTitle>{detalhe?.nomeCompleto ?? "Usuário"}</DialogTitle>
          <DialogDescription>{detalhe ? detalhe.email : "Detalhes do usuário."}</DialogDescription>

          {erroDetalhe && <p role="alert" className="text-sm text-destructive">{erroDetalhe}</p>}
          {!detalhe && !erroDetalhe && <p className="text-sm text-muted-foreground">Carregando…</p>}

          {detalhe && (
            <div className="space-y-4">
              <div className="flex flex-wrap gap-2">
                {detalhe.status === "ATIVO"
                  ? <Badge><CircleCheck />Ativo</Badge>
                  : <Badge variant="muted"><Ban />Inativo</Badge>}
                {detalhe.id === idLogado && <Badge variant="muted">Você</Badge>}
              </div>
              <dl className="grid grid-cols-2 gap-3 text-sm">
                <div>
                  <dt className="text-xs text-muted-foreground">CPF</dt>
                  <dd>{mascararCpf(detalhe.cpf)}</dd>
                </div>
                <div>
                  <dt className="text-xs text-muted-foreground">Nascimento</dt>
                  <dd>{formatarDataNumerica(detalhe.dataNascimento)}</dd>
                </div>
              </dl>
              <div>
                <h3 className="mb-2 text-xs font-medium text-muted-foreground">Papéis</h3>
                {detalhe.papeis && detalhe.papeis.length > 0 ? (
                  <ul className="flex flex-wrap gap-2" aria-label="Papéis do usuário">
                    {detalhe.papeis.map((p) => (
                      <li key={p.id}><Badge variant="muted">{ROTULO_PERFIL[p.papel] ?? p.papel}</Badge></li>
                    ))}
                  </ul>
                ) : (
                  <p className="text-sm text-muted-foreground">Nenhum papel atribuído.</p>
                )}
              </div>
            </div>
          )}

          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setDetalhando(false)}>Fechar</Button>
            {detalhe && podeInativarUsuario(detalhe) && (
              <Button variant="destructive" onClick={() => abrirInativacao(detalhe)}><Ban />Inativar</Button>
            )}
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(inativando)} onOpenChange={(aberto) => { if (!aberto) setInativando(null); }}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Inativar usuário?</DialogTitle>
          <DialogDescription>
            {inativando && <>{inativando.nomeCompleto} não poderá mais acessar o sistema, e as sessões ativas dessa conta serão encerradas. Não é possível inativar usuários com pendências financeiras.</>}
          </DialogDescription>
          {erroInativacao && <p role="alert" className="text-sm text-destructive">{erroInativacao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setInativando(null)}>Voltar</Button>
            <Button variant="destructive" onClick={confirmarInativacao} disabled={enviando}>
              <Ban />{enviando ? "Inativando…" : "Confirmar inativação"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
