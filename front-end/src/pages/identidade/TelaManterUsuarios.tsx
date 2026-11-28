import { useEffect, useRef, useState } from "react";
import { Ban, CircleCheck, KeyRound, Pencil, Plus, Search, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { CampoDeFiltro, Filtros } from "@/components/ui/filtros";
import { Paginacao } from "@/components/ui/paginacao";
import { mascararCpf } from "@/lib/cpf";
import { formatarDataNumerica } from "@/lib/datas";
import { useRequisicaoAtual } from "@/lib/useRequisicaoAtual";
import { iniciais } from "@/lib/utils";
import { mensagemDeErro as mensagem } from "@/services/api";
import { atualizarUsuario, buscarUsuario, cadastrarUsuario, inativarUsuario, listarUsuarios } from "@/services/identidade/usuariosService";
import { ROTULO_PERFIL, type AtualizarUsuarioRequest, type CadastrarUsuarioRequest, type Perfil, type StatusUsuario, type Usuario } from "@/services/identidade/tipos";
import type { Pagina } from "@/services/comunicacao/tipos";
import { FormularioUsuario } from "./FormularioUsuario";
import { TelaGerenciarPapelDoUsuario } from "./TelaGerenciarPapelDoUsuario";
import { TelaRedefinirSenhaDoUsuario } from "./TelaRedefinirSenhaDoUsuario";

const TAMANHO_PAGINA = 10;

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
 * Manter Usuários (cadastro, listagem, detalhes, edição e inativação).
 * Porteiro, Síndico e Administrador cadastram e consultam usuários; só o Administrador edita, inativa e redefine a senha.
 * O usuário logado não edita nem inativa a própria conta por aqui (isso é feito em Minha conta),
 * e usuários inativos não podem ser editados.
 * A nova senha aparece uma única vez, para o Administrador repassá-la ao usuário.
 */
export default function TelaManterUsuarios() {
  const { sessao, perfilAtivo } = useAuth();
  const ehAdministrador = perfilAtivo === "ADMINISTRADOR";
  const idLogado = sessao?.usuario.id;

  const [pagina, setPagina] = useState<Pagina<Usuario> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [filtros, setFiltros] = useState({ busca: "", status: "ATIVO" as StatusUsuario | "", papel: "" as Perfil | "" });
  const [recarga, setRecarga] = useState(0); // muda a cada cadastro/edição/inativação para refazer a consulta
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState<Aviso | null>(null);
  const [lembreteSenha, setLembreteSenha] = useState(false); // destaca o lembrete após um cadastro

  const [cadastrando, setCadastrando] = useState(false);
  const [editando, setEditando] = useState<Edicao | null>(null);
  const [salvandoFormulario, setSalvandoFormulario] = useState(false);

  const [detalhando, setDetalhando] = useState(false);
  const [detalhe, setDetalhe] = useState<Usuario | null>(null);
  const [erroDetalhe, setErroDetalhe] = useState("");
  const [sucessoDetalhe, setSucessoDetalhe] = useState<Aviso | null>(null);
  const novaRequisicaoDeDetalhe = useRequisicaoAtual();

  const [enviandoPapel, setEnviandoPapel] = useState(false);

  const [inativando, setInativando] = useState<Usuario | null>(null);
  const [erroInativacao, setErroInativacao] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [redefinindo, setRedefinindo] = useState<Usuario | null>(null);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas enquanto o usuário digita
    listarUsuarios({
      busca: filtros.busca.trim(), status: filtros.status || undefined, papel: filtros.papel || undefined,
      page: numeroPagina, size: TAMANHO_PAGINA,
    })
      .then((resultado) => {
        if (!atual) return;
        // Inativou o último usuário da última página (com o filtro de ativos): volta para a nova última página
        if (resultado.content.length === 0 && numeroPagina > 0) {
          setNumeroPagina(Math.max(resultado.totalPages - 1, 0));
          return;
        }
        setErroLista("");
        setPagina(resultado);
      })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [filtros, numeroPagina, recarga]);

  function alterarFiltros(novos: typeof filtros) {
    setFiltros(novos);
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  /** Erros sobem para o FormularioUsuario, que os mostra no próprio formulário. */
  async function cadastrar(dados: CadastrarUsuarioRequest) {
    setSalvandoFormulario(true);
    let usuario;
    try {
      usuario = await cadastrarUsuario(dados);
    } finally {
      setSalvandoFormulario(false);
    }
    setCadastrando(false);
    setSucesso({ titulo: "Usuário cadastrado", texto: `Usuário ${usuario.nomeCompleto} cadastrado.` });
    setLembreteSenha(true);
    setRecarga((contador) => contador + 1);
    void abrirDetalhe(usuario.id); // segue direto para os detalhes, para atribuir os papéis
  }

  async function abrirDetalhe(id: string) {
    const ehAtual = novaRequisicaoDeDetalhe();
    setDetalhe(null);
    setErroDetalhe("");
    setSucessoDetalhe(null);
    setDetalhando(true);
    try {
      const usuario = await buscarUsuario(id);
      if (ehAtual()) setDetalhe(usuario);
    } catch (e) {
      if (ehAtual()) setErroDetalhe(mensagem(e));
    }
  }

  function fecharDetalhe() {
    if (enviandoPapel) return;
    novaRequisicaoDeDetalhe();
    setDetalhando(false);
  }


  /** Só o Administrador edita e inativa; nunca a própria conta por aqui, nem quem já está inativo. */
  const podeAdministrarUsuario = (u: Usuario) => ehAdministrador && u.status === "ATIVO" && u.id !== idLogado;

  /** Diferente da edição e da inativação, o Administrador também redefine a própria senha. */
  const podeRedefinirSenha = (u: Usuario) => ehAdministrador && u.status === "ATIVO";

  function abrirEdicao(usuario: Usuario, origem: Edicao["origem"]) {
    setDetalhando(false); // o formulário substitui os detalhes enquanto estiver aberto
    setEditando({ usuario, origem });
  }

  /** Fecha a edição e volta para onde ela foi aberta. */
  function fecharEdicao() {
    if (salvandoFormulario) return;
    if (editando?.origem === "detalhes") setDetalhando(true);
    setEditando(null);
  }

  async function salvarEdicao(dados: AtualizarUsuarioRequest) {
    if (!editando) return;
    setSalvandoFormulario(true);
    let atualizado;
    try {
      atualizado = await atualizarUsuario(editando.usuario.id, dados);
    } finally {
      setSalvandoFormulario(false);
    }
    const mensagemSucesso = { titulo: "Dados atualizados", texto: `Dados do usuário ${atualizado.nomeCompleto} atualizados com sucesso.` };
    if (editando.origem === "detalhes") {
      // a resposta do PATCH não traz os papéis: mantém os que já estavam carregados
      setDetalhe((atual) => ({ ...atualizado, papeis: atual?.papeis ?? null }));
      setSucessoDetalhe(mensagemSucesso);
    } else {
      setSucesso(mensagemSucesso);
      setLembreteSenha(false);
    }
    if (editando.origem === "detalhes") setDetalhando(true);
    setEditando(null);
    setRecarga((contador) => contador + 1);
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
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroInativacao(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  function abrirRedefinicao(usuario: Usuario) {
    setDetalhando(false);
    setRedefinindo(usuario);
  }

  const usuarios = pagina?.content;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Identidade</p>
          <h1 className="font-display text-3xl font-semibold">Usuários</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {ehAdministrador ? "Cadastre, consulte, edite, inative e redefina a senha dos usuários do sistema." : "Cadastre e consulte os usuários do sistema."}
          </p>
        </div>
        <Button onClick={() => setCadastrando(true)}><Plus />Novo usuário</Button>
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-busca" rotulo="Nome" className="sm:w-56">
          <div className="relative">
            <Search size={14} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <Input id="filtro-busca" className="pl-8" placeholder="Ex.: Maria" value={filtros.busca}
              onChange={(e) => alterarFiltros({ ...filtros, busca: e.target.value })} />
          </div>
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-status" rotulo="Status" className="sm:w-40">
          <NativeSelect id="filtro-status" value={filtros.status}
            onChange={(e) => alterarFiltros({ ...filtros, status: e.target.value as StatusUsuario | "" })}>
            <option value="">Todos</option>
            <option value="ATIVO">Ativos</option>
            <option value="INATIVO">Inativos</option>
          </NativeSelect>
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-papel" rotulo="Papel" className="sm:w-40">
          <NativeSelect id="filtro-papel" value={filtros.papel}
            onChange={(e) => alterarFiltros({ ...filtros, papel: e.target.value as Perfil | "" })}>
            <option value="">Todos</option>
            {(Object.keys(ROTULO_PERFIL) as Perfil[]).map((papel) => <option key={papel} value={papel}>{ROTULO_PERFIL[papel]}</option>)}
          </NativeSelect>
        </CampoDeFiltro>
      </Filtros>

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
        {usuarios?.map((usuario) => {
          const ehVoce = usuario.id === idLogado;
          return (
            <li key={usuario.id}>
              <Card className={usuario.status === "INATIVO" ? "h-full opacity-70" : "h-full"}>
                <CardContent className="flex h-full flex-col gap-3 p-4 sm:p-5">
                  <div className="flex items-start gap-3">
                    <div className="grid size-10 shrink-0 place-items-center rounded-full bg-secondary text-sm font-semibold text-secondary-foreground">
                      {iniciais(usuario.nomeCompleto)}
                    </div>
                    <div className="min-w-0">
                      <strong className="block truncate text-base">{usuario.nomeCompleto}</strong>
                      <span className="block truncate text-sm text-muted-foreground">{usuario.email}</span>
                    </div>
                  </div>
                  <dl className="grid grid-cols-2 gap-2 text-sm">
                    <div>
                      <dt className="text-xs text-muted-foreground">CPF</dt>
                      <dd>{mascararCpf(usuario.cpf)}</dd>
                    </div>
                    <div>
                      <dt className="text-xs text-muted-foreground">Nascimento</dt>
                      <dd>{formatarDataNumerica(usuario.dataNascimento)}</dd>
                    </div>
                  </dl>
                  <div className="flex flex-wrap gap-2">
                    {usuario.status === "ATIVO"
                      ? <Badge><CircleCheck />Ativo</Badge>
                      : <Badge variant="muted"><Ban />Inativo</Badge>}
                    {ehVoce && <Badge variant="muted">Você</Badge>}
                  </div>
                  <div className="mt-auto flex flex-wrap justify-end gap-2 pt-1">
                    <Button variant="outline" size="sm" onClick={() => abrirDetalhe(usuario.id)}
                      aria-label={`Ver detalhes de ${usuario.nomeCompleto}`}>
                      Ver detalhes
                    </Button>
                    {podeRedefinirSenha(usuario) && (
                        <Button variant="outline" size="sm" onClick={() => abrirRedefinicao(usuario)}
                          aria-label={`Redefinir senha de ${usuario.nomeCompleto}`}>
                          <KeyRound />Redefinir senha
                        </Button>
                    )}
                    {podeAdministrarUsuario(usuario) && (
                      <>
                        <Button variant="outline" size="sm" onClick={() => abrirEdicao(usuario, "lista")}
                          aria-label={`Editar ${usuario.nomeCompleto}`}>
                          <Pencil />Editar
                        </Button>
                        <Button variant="outline" size="sm" className="text-destructive" onClick={() => abrirInativacao(usuario)}
                          aria-label={`Inativar ${usuario.nomeCompleto}`}>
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

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={cadastrando} onOpenChange={(aberto) => { if (!aberto && !salvandoFormulario) setCadastrando(false); }}>
        <DialogContent>
          <DialogTitle>Novo usuário</DialogTitle>
          <DialogDescription>O usuário é cadastrado como ativo. E-mail e CPF não podem se repetir. Em seguida, você poderá atribuir os papéis dele.</DialogDescription>
          {cadastrando && <FormularioUsuario modo="criacao" aoEnviar={cadastrar} aoCancelar={() => setCadastrando(false)} />}
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(editando)} onOpenChange={(aberto) => { if (!aberto) fecharEdicao(); }}>
        <DialogContent>
          <DialogTitle>Editar usuário</DialogTitle>
          <DialogDescription>Altere os dados cadastrais de {editando?.usuario.nomeCompleto}. E-mail e CPF não podem pertencer a outro usuário.</DialogDescription>
          {editando && (
            <FormularioUsuario key={editando.usuario.id} modo="edicao" usuario={editando.usuario}
              aoEnviar={salvarEdicao} aoCancelar={fecharEdicao} />
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={detalhando} onOpenChange={(aberto) => { if (!aberto) fecharDetalhe(); }}>
        <DialogContent className="sm:max-w-xl">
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
              {detalhe.status === "ATIVO" && !detalhe.papeis?.length && (
                <Alert variant="warning">
                  <TriangleAlert className="size-4" />
                  <AlertTitle>Usuário sem papéis</AlertTitle>
                  <AlertDescription>Este usuário ainda não conseguirá entrar no sistema até que algum papel seja atribuído.</AlertDescription>
                </Alert>
              )}
              <TelaGerenciarPapelDoUsuario usuario={detalhe} aoAtualizar={setDetalhe}
                aoMudarEnvio={(emAndamento) => { setEnviandoPapel(emAndamento); if (emAndamento) setSucessoDetalhe(null); }} />
            </div>
          )}

          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={fecharDetalhe} disabled={enviandoPapel}>Fechar</Button>
            {detalhe && podeRedefinirSenha(detalhe) && (
              <Button variant="outline" onClick={() => abrirRedefinicao(detalhe)} disabled={enviandoPapel}><KeyRound />Redefinir senha</Button>
            )}
            {detalhe && podeAdministrarUsuario(detalhe) && (
              <>
                <Button variant="outline" onClick={() => abrirEdicao(detalhe, "detalhes")} disabled={enviandoPapel}><Pencil />Editar</Button>
                <Button variant="destructive" onClick={() => abrirInativacao(detalhe)} disabled={enviandoPapel}><Ban />Inativar</Button>
              </>
            )}
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(inativando)} onOpenChange={(aberto) => { if (!aberto && !enviando) setInativando(null); }}>
        <DialogContent>
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Inativar usuário?</DialogTitle>
          <DialogDescription>
            {inativando && <>{inativando.nomeCompleto} não poderá mais acessar o sistema, e as sessões ativas dessa conta serão encerradas. Não é possível inativar usuários com pendências financeiras ou vinculados a uma unidade habitacional.</>}
          </DialogDescription>
          {erroInativacao && <p role="alert" className="text-sm text-destructive">{erroInativacao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setInativando(null)} disabled={enviando}>Voltar</Button>
            <Button variant="destructive" onClick={confirmarInativacao} disabled={enviando}>
              <Ban />{enviando ? "Inativando…" : "Confirmar inativação"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>

      <TelaRedefinirSenhaDoUsuario usuario={redefinindo} aoFechar={() => setRedefinindo(null)} aoRedefinir={() => setLembreteSenha(false)} />
    </div>
  );
}
