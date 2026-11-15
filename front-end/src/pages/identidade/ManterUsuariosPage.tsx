import { useEffect, useState, type FormEvent } from "react";
import { Ban, CircleCheck, Filter, KeyRound, Plus, Search, TriangleAlert, X } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { formatarCpf, mascararCpf, somenteDigitos } from "@/lib/cpf";
import { dataDeHoje, formatarDataNumerica, somarDias } from "@/lib/datas";
import { iniciais } from "@/lib/utils";
import { mensagemDeErro as mensagem } from "@/services/api";
import { adicionarPapel, PAPEIS_GERENCIAVEIS, removerPapel } from "@/services/identidade/papeisService";
import { buscarUsuario, cadastrarUsuario, inativarUsuario, listarUsuarios } from "@/services/identidade/usuariosService";
import { ROTULO_PERFIL, type PapelUsuario, type Perfil, type StatusUsuario, type Usuario } from "@/services/identidade/tipos";

/** Restrições do CadastrarUsuarioRequestDTO (Dicionário de Dados do Usuário). */
const MAX_NOME = 120;
const TAMANHO_CPF = 11;
const MIN_SENHA = 8;
/** Validação simples, no mesmo espírito do @Email do back-end (que dá a palavra final). */
const EMAIL_VALIDO = /^[^\s@]+@[^\s@]+$/;

const CADASTRO_VAZIO = { nomeCompleto: "", email: "", cpf: "", dataNascimento: "", senha: "", confirmacaoSenha: "" };

/**
 * UC — Manter Usuários (cadastro, listagem, detalhes e inativação) e Gerenciar Papel do Usuário.
 * Porteiro, Síndico e Administrador cadastram e consultam usuários; só o Administrador inativa.
 * Nos detalhes, cada perfil adiciona e remove só os papéis da sua alçada (PAPEIS_GERENCIAVEIS);
 * papéis de usuários inativos não podem ser alterados.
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
  const [lembreteSenha, setLembreteSenha] = useState(false); // destaca o lembrete após um cadastro

  const [cadastrando, setCadastrando] = useState(false);
  const [novo, setNovo] = useState(CADASTRO_VAZIO);
  const [erroCadastro, setErroCadastro] = useState("");
  const [cadastrandoEnvio, setCadastrandoEnvio] = useState(false);

  const [detalhando, setDetalhando] = useState(false);
  const [detalhe, setDetalhe] = useState<Usuario | null>(null);
  const [erroDetalhe, setErroDetalhe] = useState("");

  const [novoPapel, setNovoPapel] = useState<Perfil | "">("");
  const [removendoPapel, setRemovendoPapel] = useState<PapelUsuario | null>(null);
  const [erroPapel, setErroPapel] = useState("");
  const [enviandoPapel, setEnviandoPapel] = useState(false);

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

  function abrirCadastro() {
    setNovo(CADASTRO_VAZIO);
    setErroCadastro("");
    setCadastrando(true);
  }

  async function cadastrar(evento: FormEvent) {
    evento.preventDefault();
    setErroCadastro("");
    setCadastrandoEnvio(true);
    try {
      const usuario = await cadastrarUsuario({
        nomeCompleto: novo.nomeCompleto.trim(),
        email: novo.email.trim(),
        cpf: novo.cpf,
        dataNascimento: novo.dataNascimento,
        senha: novo.senha,
      });
      setCadastrando(false);
      setSucesso(`Usuário ${usuario.nomeCompleto} cadastrado.`);
      setLembreteSenha(true);
      setRecarga((n) => n + 1);
      void abrirDetalhe(usuario.id); // segue direto para os detalhes, para atribuir os papéis
    } catch (e) {
      setErroCadastro(mensagem(e));
    } finally {
      setCadastrandoEnvio(false);
    }
  }

  async function abrirDetalhe(id: string) {
    setDetalhe(null);
    setErroDetalhe("");
    setNovoPapel("");
    setRemovendoPapel(null);
    setErroPapel("");
    setDetalhando(true);
    try {
      setDetalhe(await buscarUsuario(id));
    } catch (e) {
      setErroDetalhe(mensagem(e));
    }
  }

  const papeisGerenciaveis = perfilAtivo ? PAPEIS_GERENCIAVEIS[perfilAtivo] : [];
  const podeGerenciarPapel = (u: Usuario, papel: Perfil) => u.status === "ATIVO" && papeisGerenciaveis.includes(papel);

  /** Executa uma alteração de papel e recarrega os detalhes (as rotas de papel não devolvem o usuário). */
  async function alterarPapel(operacao: () => Promise<void>) {
    if (!detalhe) return;
    setErroPapel("");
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
      setLembreteSenha(false);
      setInativando(null);
      setRecarga((n) => n + 1);
    } catch (e) {
      setErroInativacao(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  /** Papéis da alçada do perfil que o usuário detalhado (ativo) ainda não possui. */
  const papeisDisponiveis = detalhe?.status === "ATIVO"
    ? papeisGerenciaveis.filter((papel) => !detalhe.papeis?.some((p) => p.papel === papel))
    : [];

  const dataMaxima = somarDias(dataDeHoje(), -1); // o back-end exige data de nascimento no passado
  const emailInvalido = novo.email.trim() !== "" && !EMAIL_VALIDO.test(novo.email.trim());
  const senhaCurta = novo.senha !== "" && novo.senha.length < MIN_SENHA;
  const senhasDiferentes = novo.confirmacaoSenha !== "" && novo.confirmacaoSenha !== novo.senha;
  const podeCadastrar =
    novo.nomeCompleto.trim() !== "" &&
    EMAIL_VALIDO.test(novo.email.trim()) &&
    novo.cpf.length === TAMANHO_CPF &&
    novo.dataNascimento !== "" && novo.dataNascimento <= dataMaxima &&
    novo.senha.length >= MIN_SENHA &&
    novo.confirmacaoSenha === novo.senha &&
    !cadastrandoEnvio;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Identidade</p>
          <h1 className="font-display text-3xl font-semibold">Usuários</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {podeInativar ? "Cadastre, consulte e inative os usuários do sistema." : "Cadastre e consulte os usuários do sistema."}
          </p>
        </div>
        <Button onClick={abrirCadastro}><Plus />Novo usuário</Button>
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

      <Dialog open={cadastrando} onOpenChange={setCadastrando}>
        <DialogContent className="max-h-[calc(100vh-2rem)] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
          <DialogTitle>Novo usuário</DialogTitle>
          <DialogDescription>O usuário é cadastrado como ativo. E-mail e CPF não podem se repetir. Em seguida, você poderá atribuir os papéis dele.</DialogDescription>
          <form onSubmit={cadastrar} className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="nome-usuario">Nome completo</Label>
              <Input id="nome-usuario" autoComplete="off" maxLength={MAX_NOME} value={novo.nomeCompleto}
                onChange={(e) => setNovo({ ...novo, nomeCompleto: e.target.value })} />
              <p className="text-right text-xs text-muted-foreground">{novo.nomeCompleto.length}/{MAX_NOME}</p>
            </div>
            <div className="space-y-2">
              <Label htmlFor="email-usuario">E-mail</Label>
              <Input id="email-usuario" type="email" autoComplete="off" placeholder="nome@exemplo.com" value={novo.email}
                aria-invalid={emailInvalido} onChange={(e) => setNovo({ ...novo, email: e.target.value })} />
              {emailInvalido && <p className="text-xs text-destructive">Informe um e-mail válido.</p>}
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="cpf-usuario">CPF</Label>
                <Input id="cpf-usuario" inputMode="numeric" autoComplete="off" placeholder="000.000.000-00" value={formatarCpf(novo.cpf)}
                  onChange={(e) => setNovo({ ...novo, cpf: somenteDigitos(e.target.value).slice(0, TAMANHO_CPF) })} />
                <p className="text-right text-xs text-muted-foreground">{novo.cpf.length}/{TAMANHO_CPF}</p>
              </div>
              <div className="space-y-2">
                <Label htmlFor="nascimento-usuario">Data de nascimento</Label>
                <Input id="nascimento-usuario" type="date" max={dataMaxima} value={novo.dataNascimento}
                  onChange={(e) => setNovo({ ...novo, dataNascimento: e.target.value })} />
              </div>
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="senha-usuario">Senha</Label>
                <Input id="senha-usuario" type="password" autoComplete="new-password" value={novo.senha}
                  aria-invalid={senhaCurta} onChange={(e) => setNovo({ ...novo, senha: e.target.value })} />
                <p className={senhaCurta ? "text-xs text-destructive" : "text-xs text-muted-foreground"}>Mínimo de {MIN_SENHA} caracteres.</p>
              </div>
              <div className="space-y-2">
                <Label htmlFor="confirmacao-senha-usuario">Confirmar senha</Label>
                <Input id="confirmacao-senha-usuario" type="password" autoComplete="new-password" value={novo.confirmacaoSenha}
                  aria-invalid={senhasDiferentes} onChange={(e) => setNovo({ ...novo, confirmacaoSenha: e.target.value })} />
                {senhasDiferentes && <p className="text-xs text-destructive">As senhas não conferem.</p>}
              </div>
            </div>
            {erroCadastro && <p role="alert" className="text-sm text-destructive">{erroCadastro}</p>}
            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={() => setCadastrando(false)}>Cancelar</Button>
              <Button type="submit" disabled={!podeCadastrar}>{cadastrandoEnvio ? "Cadastrando…" : "Cadastrar"}</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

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
                    {detalhe.papeis.map((p) => {
                      const rotulo = ROTULO_PERFIL[p.papel] ?? p.papel;
                      return (
                        <li key={p.id}>
                          <Badge variant="muted" className={podeGerenciarPapel(detalhe, p.papel) ? "pr-1" : undefined}>
                            {rotulo}
                            {podeGerenciarPapel(detalhe, p.papel) && (
                              <button type="button" className="rounded p-0.5 hover:bg-background hover:text-destructive disabled:opacity-50"
                                aria-label={`Remover papel ${rotulo}`} disabled={enviandoPapel}
                                onClick={() => { setErroPapel(""); setRemovendoPapel(p); }}>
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
