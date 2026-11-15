import { useEffect, useRef, useState } from "react";
import { Ban, CircleCheck, Filter, KeyRound, Pencil, Plus, Search, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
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
import { atualizarUsuario, buscarUsuario, cadastrarUsuario, inativarUsuario, listarUsuarios } from "@/services/identidade/usuariosService";
import { ROTULO_PERFIL, type AtualizarUsuarioRequest, type CadastrarUsuarioRequest, type StatusUsuario, type Usuario } from "@/services/identidade/tipos";
import { FormularioUsuario } from "./FormularioUsuario";

/** Edição em andamento e de onde ela foi aberta (para voltar ao mesmo lugar depois de salvar). */
type Edicao = { usuario: Usuario; origem: "lista" | "detalhes" };

/**
 * Mensagem de uma operação concluída, com título. `neutro` é para resultados restritivos
 * (ex.: inativação), que deram certo mas não devem aparecer em verde como uma boa notícia.
 */
type Aviso = { titulo: string; texto: string; neutro?: boolean };

/** Alerta de operação concluída, rolado para a área visível ao aparecer (o usuário pode estar no fim da lista). */
function AvisoSucesso({ aviso }: { aviso: Aviso }) {
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => { ref.current?.scrollIntoView?.({ behavior: "smooth", block: "nearest" }); }, [aviso]);
  return (
    <Alert ref={ref} variant={aviso.neutro ? "default" : "success"}>
      {aviso.neutro ? <Ban className="size-4" /> : <CircleCheck className="size-4" />}
      <AlertTitle>{aviso.titulo}</AlertTitle>
      <AlertDescription>{aviso.texto}</AlertDescription>
    </Alert>
  );
}

/**
 * UC — Manter Usuários (cadastro, listagem, detalhes, edição e inativação).
 * Porteiro, Síndico e Administrador cadastram e consultam usuários; só o Administrador edita e inativa.
 * O usuário logado não edita nem inativa a própria conta por aqui (RF10 — isso é feito em Minha conta),
 * e usuários inativos não podem ser editados.
 */
export default function ManterUsuariosPage() {
  const { sessao, perfilAtivo } = useAuth();
  const ehAdministrador = perfilAtivo === "ADMINISTRADOR";
  const idLogado = sessao?.usuario.id;

  const [usuarios, setUsuarios] = useState<Usuario[] | null>(null);
  const [filtros, setFiltros] = useState({ busca: "", status: "ATIVO" as StatusUsuario | "" });
  const [recarga, setRecarga] = useState(0); // muda a cada cadastro/edição/inativação para refazer a consulta
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState<Aviso | null>(null);
  const [lembreteSenha, setLembreteSenha] = useState(false); // destaca o lembrete após um cadastro

  const [cadastrando, setCadastrando] = useState(false);
  const [editando, setEditando] = useState<Edicao | null>(null);

  const [detalhando, setDetalhando] = useState(false);
  const [detalhe, setDetalhe] = useState<Usuario | null>(null);
  const [erroDetalhe, setErroDetalhe] = useState("");
  const [sucessoDetalhe, setSucessoDetalhe] = useState<Aviso | null>(null);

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

  /** Erros sobem para o FormularioUsuario, que os mostra no próprio formulário. */
  async function cadastrar(dados: CadastrarUsuarioRequest) {
    const usuario = await cadastrarUsuario(dados);
    setCadastrando(false);
    setSucesso({ titulo: "Usuário cadastrado", texto: `Usuário ${usuario.nomeCompleto} cadastrado.` });
    setLembreteSenha(true);
    setRecarga((n) => n + 1);
  }

  async function abrirDetalhe(id: string) {
    setDetalhe(null);
    setErroDetalhe("");
    setSucessoDetalhe(null);
    setDetalhando(true);
    try {
      setDetalhe(await buscarUsuario(id));
    } catch (e) {
      setErroDetalhe(mensagem(e));
    }
  }

  /** Só o Administrador edita e inativa; nunca a própria conta por aqui, nem quem já está inativo. */
  const podeAdministrarUsuario = (u: Usuario) => ehAdministrador && u.status === "ATIVO" && u.id !== idLogado;

  function abrirEdicao(usuario: Usuario, origem: Edicao["origem"]) {
    setDetalhando(false); // o formulário substitui os detalhes enquanto estiver aberto
    setEditando({ usuario, origem });
  }

  /** Fecha a edição e volta para onde ela foi aberta. */
  function fecharEdicao() {
    if (editando?.origem === "detalhes") setDetalhando(true);
    setEditando(null);
  }

  async function salvarEdicao(dados: AtualizarUsuarioRequest) {
    if (!editando) return;
    const atualizado = await atualizarUsuario(editando.usuario.id, dados);
    const mensagemSucesso = { titulo: "Dados atualizados", texto: `Dados do usuário ${atualizado.nomeCompleto} atualizados com sucesso.` };
    if (editando.origem === "detalhes") {
      // a resposta do PATCH não traz os papéis: mantém os que já estavam carregados
      setDetalhe((atual) => ({ ...atualizado, papeis: atual?.papeis ?? null }));
      setSucessoDetalhe(mensagemSucesso);
    } else {
      setSucesso(mensagemSucesso);
      setLembreteSenha(false);
    }
    fecharEdicao();
    setRecarga((n) => n + 1);
  }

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
      setSucesso({ titulo: "Usuário inativado", texto: `${inativando.nomeCompleto} foi inativado(a). As sessões ativas dessa conta foram encerradas.`, neutro: true });
      setLembreteSenha(false);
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
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Identidade</p>
          <h1 className="font-display text-3xl font-semibold">Usuários</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {ehAdministrador ? "Cadastre, consulte, edite e inative os usuários do sistema." : "Cadastre e consulte os usuários do sistema."}
          </p>
        </div>
        <Button onClick={() => setCadastrando(true)}><Plus />Novo usuário</Button>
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

      {sucesso && <AvisoSucesso aviso={sucesso} />}
      {lembreteSenha && (
        <Alert variant="warning">
          <KeyRound className="size-4" />
          <AlertTitle>Lembre-se de repassar a senha</AlertTitle>
          <AlertDescription>Informe ao novo usuário a senha definida no cadastro para que ele(a) possa acessar o sistema.</AlertDescription>
        </Alert>
      )}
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
                    {podeAdministrarUsuario(u) && (
                      <>
                        <Button variant="outline" size="sm" onClick={() => abrirEdicao(u, "lista")}
                          aria-label={`Editar ${u.nomeCompleto}`}>
                          <Pencil />Editar
                        </Button>
                        <Button variant="outline" size="sm" className="text-destructive" onClick={() => abrirInativacao(u)}
                          aria-label={`Inativar ${u.nomeCompleto}`}>
                          <Ban />Inativar
                        </Button>
                      </>
                    )}
                  </div>
                </CardContent>
              </Card>
            </li>
          );
        })}
      </ul>

      <Dialog open={cadastrando} onOpenChange={setCadastrando}>
        <DialogContent className="max-h-[calc(100vh-2rem)] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
          <DialogTitle>Novo usuário</DialogTitle>
          <DialogDescription>O usuário é cadastrado como ativo. E-mail e CPF não podem se repetir.</DialogDescription>
          <Alert variant="warning">
            <TriangleAlert className="size-4" />
            <AlertTitle>Usuário sem papéis</AlertTitle>
            <AlertDescription>O usuário será criado sem papéis e ainda não conseguirá entrar no sistema até que algum papel seja atribuído.</AlertDescription>
          </Alert>
          {cadastrando && <FormularioUsuario modo="criacao" aoEnviar={cadastrar} aoCancelar={() => setCadastrando(false)} />}
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(editando)} onOpenChange={(aberto) => { if (!aberto) fecharEdicao(); }}>
        <DialogContent className="max-h-[calc(100vh-2rem)] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
          <DialogTitle>Editar usuário</DialogTitle>
          <DialogDescription>Altere os dados cadastrais de {editando?.usuario.nomeCompleto}. E-mail e CPF não podem pertencer a outro usuário.</DialogDescription>
          {editando && (
            <FormularioUsuario key={editando.usuario.id} modo="edicao" usuario={editando.usuario}
              aoEnviar={salvarEdicao} aoCancelar={fecharEdicao} />
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={detalhando} onOpenChange={setDetalhando}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <DialogTitle>{detalhe?.nomeCompleto ?? "Usuário"}</DialogTitle>
          <DialogDescription>{detalhe ? detalhe.email : "Detalhes do usuário."}</DialogDescription>

          {sucessoDetalhe && <AvisoSucesso aviso={sucessoDetalhe} />}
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
            {detalhe && podeAdministrarUsuario(detalhe) && (
              <>
                <Button variant="outline" onClick={() => abrirEdicao(detalhe, "detalhes")}><Pencil />Editar</Button>
                <Button variant="destructive" onClick={() => abrirInativacao(detalhe)}><Ban />Inativar</Button>
              </>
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
