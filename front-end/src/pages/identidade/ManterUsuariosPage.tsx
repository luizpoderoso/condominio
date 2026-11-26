import { useEffect, useRef, useState, type FormEvent } from "react";
import { Ban, CircleCheck, Copy, KeyRound, Pencil, Plus, Search, TriangleAlert, X } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { CampoDeFiltro, Filtros } from "@/components/ui/filtros";
import { Paginacao } from "@/components/ui/paginacao";
import { mascararCpf } from "@/lib/cpf";
import { formatarDataNumerica } from "@/lib/datas";
import { useRequisicaoAtual } from "@/lib/useRequisicaoAtual";
import { iniciais } from "@/lib/utils";
import { mensagemDeErro as mensagem } from "@/services/api";
import { adicionarPapel, PAPEIS_GERENCIAVEIS, removerPapel } from "@/services/identidade/papeisService";
import { atualizarUsuario, buscarUsuario, cadastrarUsuario, inativarUsuario, listarUsuarios, redefinirSenhaDoUsuario } from "@/services/identidade/usuariosService";
import { ROTULO_PERFIL, type AtualizarUsuarioRequest, type CadastrarUsuarioRequest, type PapelUsuario, type Perfil, type StatusUsuario, type Usuario } from "@/services/identidade/tipos";
import type { Pagina } from "@/services/comunicacao/tipos";
import { FormularioUsuario } from "./FormularioUsuario";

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
 * Manter Usuários (cadastro, listagem, detalhes, edição, inativação e redefinição de senha) e Gerenciar Papel do Usuário.
 * Porteiro, Síndico e Administrador cadastram e consultam usuários; só o Administrador edita, inativa e redefine a senha.
 * O usuário logado não edita, inativa nem redefine a própria senha por aqui (isso é feito em Minha conta),
 * e usuários inativos não podem ser editados.
 * A nova senha aparece uma única vez, para o Administrador repassá-la ao usuário.
 * Nos detalhes, cada perfil adiciona e remove só os papéis da sua alçada (PAPEIS_GERENCIAVEIS);
 * papéis de usuários inativos não podem ser alterados.
 */
export default function ManterUsuariosPage() {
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

  const [novoPapel, setNovoPapel] = useState<Perfil | "">("");
  const [removendoPapel, setRemovendoPapel] = useState<PapelUsuario | null>(null);
  const [erroPapel, setErroPapel] = useState("");
  const [enviandoPapel, setEnviandoPapel] = useState(false);

  const [inativando, setInativando] = useState<Usuario | null>(null);
  const [erroInativacao, setErroInativacao] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [redefinindo, setRedefinindo] = useState<Usuario | null>(null);
  const [novaSenha, setNovaSenha] = useState(""); // só existe na memória enquanto o diálogo está aberto
  const [senhaCopiada, setSenhaCopiada] = useState(false);
  const [erroRedefinicao, setErroRedefinicao] = useState("");
  const [enviandoRedefinicao, setEnviandoRedefinicao] = useState(false);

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
    setNovoPapel("");
    setRemovendoPapel(null);
    setErroPapel("");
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

  const papeisGerenciaveis = perfilAtivo ? PAPEIS_GERENCIAVEIS[perfilAtivo] : [];
  const podeGerenciarPapel = (u: Usuario, papel: Perfil) => u.status === "ATIVO" && papeisGerenciaveis.includes(papel);

  /** Executa uma alteração de papel e recarrega os detalhes (as rotas de papel não devolvem o usuário). */
  async function alterarPapel(operacao: () => Promise<void>) {
    if (!detalhe) return;
    setErroPapel("");
    setSucessoDetalhe(null);
    setEnviandoPapel(true);
    try {
      await operacao();
      setDetalhe(await buscarUsuario(detalhe.id));
      setNovoPapel("");
      setRemovendoPapel(null);
    } catch (e) {
      setErroPapel(mensagem(e));
    } finally {
      setEnviandoPapel(false);
    }
  }

  function confirmarAdicaoPapel(evento: FormEvent) {
    evento.preventDefault();
    if (!detalhe || !novoPapel) return;
    const papel = novoPapel;
    void alterarPapel(() => adicionarPapel(detalhe.id, papel));
  }

  function confirmarRemocaoPapel() {
    if (!removendoPapel) return;
    const { id } = removendoPapel;
    void alterarPapel(() => removerPapel(id));
  }

  /** Só o Administrador edita e inativa; nunca a própria conta por aqui, nem quem já está inativo. */
  const podeAdministrarUsuario = (u: Usuario) => ehAdministrador && u.status === "ATIVO" && u.id !== idLogado;

  /** Diferente da edição e da inativação, o Administrador também redefine a própria senha. */
  const podeRedefinirSenha = (u: Usuario) => ehAdministrador && u.status === "ATIVO";

  function abrirEdicao(usuario: Usuario, origem: Edicao["origem"]) {
    setDetalhando(false); // o formulário substitui os detalhes enquanto estiver aberto
    setRemovendoPapel(null); // não deixa uma confirmação de remoção pendente para quando voltar
    setErroPapel("");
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
    setErroRedefinicao("");
    setNovaSenha("");
    setSenhaCopiada(false);
    setRedefinindo(usuario);
  }

  /** Descarta a senha: depois de fechar o diálogo ela não pode mais ser vista. */
  function fecharRedefinicao() {
    if (enviandoRedefinicao) return;
    setRedefinindo(null);
    setNovaSenha("");
    setSenhaCopiada(false);
    setErroRedefinicao("");
  }

  async function confirmarRedefinicao() {
    if (!redefinindo) return;
    setEnviandoRedefinicao(true);
    setErroRedefinicao("");
    try {
      const resposta = await redefinirSenhaDoUsuario(redefinindo.id);
      setNovaSenha(resposta.novaSenha);
      setLembreteSenha(false);
    } catch (e) {
      setErroRedefinicao(mensagem(e));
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

  /** Papéis da alçada do perfil que o usuário detalhado (ativo) ainda não possui. */
  const papeisDisponiveis = detalhe?.status === "ATIVO"
    ? papeisGerenciaveis.filter((papel) => !detalhe.papeis?.some((papelDoUsuario) => papelDoUsuario.papel === papel))
    : [];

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
              <div className="space-y-3">
                <h3 className="text-xs font-medium text-muted-foreground">Papéis</h3>
                {detalhe.papeis && detalhe.papeis.length > 0 ? (
                  <ul className="flex flex-wrap gap-2" aria-label="Papéis do usuário">
                    {detalhe.papeis.map((papelDoUsuario) => {
                      const rotulo = ROTULO_PERFIL[papelDoUsuario.papel] ?? papelDoUsuario.papel;
                      return (
                        <li key={papelDoUsuario.id}>
                          <Badge variant="muted" className={podeGerenciarPapel(detalhe, papelDoUsuario.papel) ? "pr-1" : undefined}>
                            {rotulo}
                            {podeGerenciarPapel(detalhe, papelDoUsuario.papel) && (
                              <button type="button" className="cursor-pointer rounded p-0.5 hover:bg-background hover:text-destructive disabled:cursor-not-allowed disabled:opacity-50"
                                aria-label={`Remover papel ${rotulo}`} disabled={enviandoPapel}
                                onClick={() => { setErroPapel(""); setRemovendoPapel(papelDoUsuario); }}>
                                <X />
                              </button>
                            )}
                          </Badge>
                        </li>
                      );
                    })}
                  </ul>
                ) : (
                  <p className="text-sm text-muted-foreground">Nenhum papel atribuído.</p>
                )}

                {removendoPapel && (
                  <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-destructive/50 p-3 text-sm">
                    <span>Remover o papel <strong>{ROTULO_PERFIL[removendoPapel.papel]}</strong> de {detalhe.nomeCompleto}?</span>
                    <div className="flex gap-2">
                      <Button variant="outline" size="sm" onClick={() => setRemovendoPapel(null)} disabled={enviandoPapel}>Não</Button>
                      <Button variant="destructive" size="sm" onClick={confirmarRemocaoPapel} disabled={enviandoPapel}>
                        {enviandoPapel ? "Removendo…" : "Sim, remover"}
                      </Button>
                    </div>
                  </div>
                )}

                {papeisDisponiveis.length > 0 && (
                  <form onSubmit={confirmarAdicaoPapel} className="flex flex-wrap items-end gap-2">
                    <div className="space-y-1.5">
                      <Label htmlFor="novo-papel" className="text-xs text-muted-foreground">Adicionar papel</Label>
                      <NativeSelect id="novo-papel" className="w-44" value={novoPapel}
                        onChange={(e) => setNovoPapel(e.target.value as Perfil | "")}>
                        <option value="">Selecione…</option>
                        {papeisDisponiveis.map((papel) => <option key={papel} value={papel}>{ROTULO_PERFIL[papel]}</option>)}
                      </NativeSelect>
                    </div>
                    <Button type="submit" variant="outline" disabled={!novoPapel || enviandoPapel}>
                      <Plus />{enviandoPapel && !removendoPapel ? "Adicionando…" : "Adicionar"}
                    </Button>
                  </form>
                )}

                {erroPapel && <p role="alert" className="text-sm text-destructive">{erroPapel}</p>}
              </div>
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

      <Dialog open={Boolean(redefinindo)} onOpenChange={(aberto) => { if (!aberto) fecharRedefinicao(); }}>
        {/* Com a senha na tela, clique fora e Esc não fecham: ela só aparece uma vez */}
        <DialogContent
          onInteractOutside={(e) => { if (novaSenha) e.preventDefault(); }}
          onEscapeKeyDown={(e) => { if (novaSenha) e.preventDefault(); }}>
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><KeyRound size={22} /></div>
          {novaSenha ? (
            <>
              <DialogTitle>Senha redefinida</DialogTitle>
              <DialogDescription>
                Repasse a nova senha a {redefinindo?.nomeCompleto}. Ela não será exibida novamente, e as sessões ativas dessa conta foram encerradas.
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
                {redefinindo && <>{redefinindo.nomeCompleto} perderá a senha atual, e as sessões ativas dessa conta serão encerradas. Uma nova senha aleatória será exibida uma única vez para você repassá-la.</>}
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
    </div>
  );
}
