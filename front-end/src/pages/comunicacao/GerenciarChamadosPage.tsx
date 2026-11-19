import { useCallback, useEffect, useState, type FormEvent } from "react";
import { CalendarDays, CircleCheck, Filter, Home, Plus, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Paginacao } from "@/components/ui/paginacao";
import { Textarea } from "@/components/ui/textarea";
import { formatarDataHora } from "@/lib/datas";
import { mensagemDeErro as mensagem } from "@/services/api";
import {
  abrirChamado, atualizarStatusChamado, buscarChamado, listarChamados, listarStatusDisponiveis,
} from "@/services/comunicacao/chamadosService";
import { ROTULO_STATUS_CHAMADO } from "@/services/comunicacao/tipos";
import { listarMinhasUnidades } from "@/services/espacos/reservasService";
import type { Unidade } from "@/services/espacos/tipos";
import type { Chamado, ChamadoResumo, Pagina, StatusChamado } from "@/services/comunicacao/tipos";

const TAMANHO_PAGINA = 10;

const MAX_TITULO = 100;

const rotuloUnidade = (u: { nome: string; bloco: string }) => `${u.nome} – Bloco ${u.bloco}`;

const FILTROS_VAZIOS = { titulo: "", de: "", ate: "" };

function StatusBadge({ status }: { status: StatusChamado }) {
  const variante = status === "ABERTO" ? "warning" : status === "EM_ANDAMENTO" ? "default" : "muted";
  return <Badge variant={variante}>{ROTULO_STATUS_CHAMADO[status]}</Badge>;
}

/**
 * Gerenciar Chamados (listagem, consulta e atualização de status).
 * O Morador vê só os chamados das suas unidades, consulta e abre chamados novos.
 * Porteiro, Síndico e Administrador veem todos e alteram o status.
 */
export default function GerenciarChamadosPage() {
  const { perfilAtivo } = useAuth();
  const ehEquipe = perfilAtivo !== "MORADOR";

  const [pagina, setPagina] = useState<Pagina<ChamadoResumo> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0); // muda a cada alteração de status para refazer a consulta
  const [rascunho, setRascunho] = useState(FILTROS_VAZIOS);
  const [filtros, setFiltros] = useState(FILTROS_VAZIOS);
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [aberto, setAberto] = useState(false);
  const [detalhe, setDetalhe] = useState<Chamado | null>(null);
  const [erroDetalhe, setErroDetalhe] = useState("");
  const [statusDisponiveis, setStatusDisponiveis] = useState<StatusChamado[] | null>(null); // null: ainda carregando
  const [erroOpcoes, setErroOpcoes] = useState("");
  const [novoStatus, setNovoStatus] = useState<StatusChamado | "">("");
  const [erroStatus, setErroStatus] = useState("");
  const [atualizando, setAtualizando] = useState(false);

  // Abertura de chamado (só Morador)
  const [emitindo, setEmitindo] = useState(false);
  const [unidades, setUnidades] = useState<Unidade[] | null>(null); // null: ainda carregando
  const [erroUnidades, setErroUnidades] = useState("");
  const [novo, setNovo] = useState({ unidadeId: "", titulo: "", descricao: "" });
  const [erroEmissao, setErroEmissao] = useState("");
  const [enviando, setEnviando] = useState(false);

  const carregar = useCallback(async () => {
    try {
      setErroLista("");
      setPagina(await listarChamados({
        titulo: filtros.titulo.trim(),
        de: filtros.de,
        ate: filtros.ate,
        page: numeroPagina,
        size: TAMANHO_PAGINA,
      }));
    } catch (e) {
      setPagina(null);
      setErroLista(mensagem(e));
    }
  }, [filtros, numeroPagina]);

  useEffect(() => { carregar(); }, [carregar, recarga]);

  function filtrar(evento: FormEvent) {
    evento.preventDefault();
    setFiltros(rascunho);
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  function limparFiltros() {
    setRascunho(FILTROS_VAZIOS);
    setFiltros(FILTROS_VAZIOS);
    setNumeroPagina(0);
  }

  function abrirEmissao() {
    setNovo({ unidadeId: "", titulo: "", descricao: "" });
    setErroEmissao("");
    setErroUnidades("");
    setUnidades(null);
    setEmitindo(true);
    listarMinhasUnidades()
      .then((lista) => {
        setUnidades(lista);
        if (lista.length === 1) setNovo((atual) => ({ ...atual, unidadeId: lista[0].id }));
      })
      .catch((e) => setErroUnidades(mensagem(e)));
  }

  async function emitir(evento: FormEvent) {
    evento.preventDefault();
    setErroEmissao("");
    setEnviando(true);
    try {
      const aberto = await abrirChamado({ unidadeId: novo.unidadeId, titulo: novo.titulo.trim(), descricao: novo.descricao.trim() });
      setEmitindo(false);
      setSucesso(`Chamado “${aberto.titulo}” aberto para ${rotuloUnidade({ nome: aberto.nomeUnidade, bloco: aberto.blocoUnidade })}. A equipe vai acompanhar por aqui.`);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroEmissao(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  /** As opções têm erro próprio: falhar aqui não pode parecer que o chamado não carregou. */
  async function carregarOpcoes(id: string) {
    setStatusDisponiveis(null);
    setErroOpcoes("");
    try {
      setStatusDisponiveis(await listarStatusDisponiveis(id));
    } catch (e) {
      setErroOpcoes(mensagem(e));
    }
  }

  async function abrirDetalhe(id: string) {
    setAberto(true);
    setDetalhe(null);
    setErroDetalhe("");
    setErroStatus("");
    setErroOpcoes("");
    setNovoStatus("");
    setStatusDisponiveis(null);
    try {
      setDetalhe(await buscarChamado(id));
    } catch (e) {
      setErroDetalhe(mensagem(e));
      return;
    }
    // Só a equipe altera status: o morador nem chega a pedir as opções
    if (ehEquipe) await carregarOpcoes(id);
  }

  async function confirmarNovoStatus() {
    if (!detalhe || !novoStatus) return;
    setAtualizando(true);
    setErroStatus("");
    try {
      const atualizado = await atualizarStatusChamado(detalhe.id, novoStatus);
      setDetalhe(atualizado);
      setNovoStatus("");
      setSucesso(`Status do chamado alterado para ${ROTULO_STATUS_CHAMADO[atualizado.status]}.`);
      setRecarga((contador) => contador + 1);
      await carregarOpcoes(atualizado.id);
    } catch (e) {
      setErroStatus(mensagem(e));
    } finally {
      setAtualizando(false);
    }
  }

  const chamados = pagina?.content ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Comunicação</p>
          <h1 className="font-display text-3xl font-semibold">Chamados de manutenção</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {ehEquipe ? "Acompanhe e atualize os chamados abertos pelos moradores." : "Acompanhe os chamados das suas unidades."}
          </p>
        </div>
        {!ehEquipe && <Button onClick={abrirEmissao}><Plus />Novo chamado</Button>}
      </div>

      <form onSubmit={filtrar} className="flex flex-wrap items-end gap-4 border-b border-border pb-6">
        <span className="flex items-center gap-2 pb-2 text-sm text-muted-foreground"><Filter size={16} />Filtros</span>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-titulo" className="text-xs text-muted-foreground">Título</Label>
          <Input id="filtro-titulo" className="w-56" value={rascunho.titulo} onChange={(e) => setRascunho({ ...rascunho, titulo: e.target.value })} />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-de" className="text-xs text-muted-foreground">De</Label>
          <Input id="filtro-de" type="date" className="w-44" value={rascunho.de} onChange={(e) => setRascunho({ ...rascunho, de: e.target.value })} />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-ate" className="text-xs text-muted-foreground">Até</Label>
          <Input id="filtro-ate" type="date" className="w-44" value={rascunho.ate} onChange={(e) => setRascunho({ ...rascunho, ate: e.target.value })} />
        </div>
        <div className="flex gap-2">
          <Button type="submit">Filtrar</Button>
          <Button type="button" variant="ghost" onClick={limparFiltros}>Limpar</Button>
        </div>
      </form>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {pagina && chamados.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhum chamado encontrado.</p>
      )}

      <ul className="grid gap-3" aria-label="Lista de chamados">
        {chamados.map((chamado) => (
          <li key={chamado.id}>
            <Card className={chamado.status === "FINALIZADO" || chamado.status === "CANCELADO" ? "opacity-80" : undefined}>
              <CardContent className="flex flex-wrap items-center gap-4 p-4 sm:p-5">
                <div className="min-w-0 flex-1 space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <strong className="text-base">{chamado.titulo}</strong>
                    <StatusBadge status={chamado.status} />
                  </div>
                  <div className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-muted-foreground">
                    <span className="flex items-center gap-1.5"><CalendarDays size={14} />{formatarDataHora(chamado.dataAbertura)}</span>
                    <span className="flex items-center gap-1.5"><Home size={14} />{chamado.nomeUnidade} – Bloco {chamado.blocoUnidade}</span>
                  </div>
                </div>
                <Button variant="outline" size="sm" onClick={() => abrirDetalhe(chamado.id)}>Ver detalhes</Button>
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={aberto} onOpenChange={setAberto}>
        <DialogContent className="max-h-[90vh] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
          <DialogTitle>{detalhe?.titulo ?? "Chamado"}</DialogTitle>
          <DialogDescription>
            {detalhe ? <>{detalhe.nomeUnidade} – Bloco {detalhe.blocoUnidade}</> : "Detalhes do chamado."}
          </DialogDescription>

          {erroDetalhe && <p role="alert" className="text-sm text-destructive">{erroDetalhe}</p>}
          {!detalhe && !erroDetalhe && <p className="text-sm text-muted-foreground">Carregando…</p>}

          {detalhe && (
            <div className="space-y-5">
              <div className="flex items-center gap-2"><StatusBadge status={detalhe.status} /></div>
              <p className="whitespace-pre-line text-sm">{detalhe.descricao}</p>

              <div>
                <h2 className="mb-2 text-sm font-semibold">Histórico</h2>
                <ol aria-label="Histórico do chamado" className="space-y-2 border-l border-border pl-4 text-sm">
                  <li><strong>Aberto</strong> <span className="text-muted-foreground">em {formatarDataHora(detalhe.dataAbertura)}</span></li>
                  {detalhe.historico.map((registro) => (
                    <li key={`${registro.statusRegistrado}-${registro.dataAlteracao}`}>
                      <strong>{ROTULO_STATUS_CHAMADO[registro.statusRegistrado]}</strong>{" "}
                      <span className="text-muted-foreground">em {formatarDataHora(registro.dataAlteracao)}</span>
                    </li>
                  ))}
                </ol>
              </div>

              {ehEquipe && erroOpcoes && (
                <div className="space-y-2 rounded-lg bg-muted p-4">
                  <p role="alert" className="text-sm text-destructive">
                    Não foi possível carregar as opções de status. {erroOpcoes}
                  </p>
                  <Button variant="outline" size="sm" onClick={() => carregarOpcoes(detalhe.id)}>
                    Tentar novamente
                  </Button>
                </div>
              )}

              {ehEquipe && statusDisponiveis !== null && (
                statusDisponiveis.length > 0 ? (
                  <div className="space-y-2 rounded-lg bg-muted p-4">
                    <Label htmlFor="novo-status">Novo status</Label>
                    <div className="flex flex-wrap gap-2">
                      <NativeSelect id="novo-status" className="w-56" value={novoStatus} onChange={(e) => setNovoStatus(e.target.value as StatusChamado | "")}>
                        <option value="">Selecione…</option>
                        {statusDisponiveis.map((status) => <option key={status} value={status}>{ROTULO_STATUS_CHAMADO[status]}</option>)}
                      </NativeSelect>
                      <Button onClick={confirmarNovoStatus} disabled={!novoStatus || atualizando}>
                        {atualizando ? "Alterando…" : "Alterar status"}
                      </Button>
                    </div>
                    {(novoStatus === "FINALIZADO" || novoStatus === "CANCELADO") && (
                      <p className="text-xs text-muted-foreground">Finalizado e cancelado são estados finais: depois disso o status não pode mais ser alterado.</p>
                    )}
                    {erroStatus && <p role="alert" className="text-sm text-destructive">{erroStatus}</p>}
                  </div>
                ) : (
                  <>
                    <p className="text-sm text-muted-foreground">Este chamado está em um estado final e não pode mais ser alterado.</p>
                    {erroStatus && <p role="alert" className="text-sm text-destructive">{erroStatus}</p>}
                  </>
                )
              )}
            </div>
          )}

          <DialogFooter><Button variant="outline" onClick={() => setAberto(false)}>Fechar</Button></DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={emitindo} onOpenChange={setEmitindo}>
        <DialogContent className="max-h-[90vh] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
          <DialogTitle>Novo chamado</DialogTitle>
          <DialogDescription>Descreva o problema de manutenção para a equipe do condomínio.</DialogDescription>

          {erroUnidades && <p role="alert" className="text-sm text-destructive">Não foi possível carregar suas unidades: {erroUnidades}</p>}
          {!unidades && !erroUnidades && <p className="text-sm text-muted-foreground">Carregando…</p>}
          {unidades?.length === 0 && (
            <p role="alert" className="text-sm text-destructive">
              Sem unidade vinculada: é necessário ter vínculo com uma unidade habitacional ativa para abrir um chamado. Procure a administração.
            </p>
          )}

          {unidades && unidades.length > 0 && (
            <form onSubmit={emitir} className="space-y-4">
              {unidades.length > 1 ? (
                <div className="space-y-2">
                  <Label htmlFor="unidade-chamado">Unidade habitacional</Label>
                  <NativeSelect id="unidade-chamado" value={novo.unidadeId} onChange={(e) => setNovo({ ...novo, unidadeId: e.target.value })}>
                    <option value="">Selecione…</option>
                    {unidades.map((unidade) => <option key={unidade.id} value={unidade.id}>{rotuloUnidade(unidade)}</option>)}
                  </NativeSelect>
                </div>
              ) : (
                <p className="text-sm">Chamado para a unidade <strong>{rotuloUnidade(unidades[0])}</strong>.</p>
              )}
              <div className="space-y-2">
                <Label htmlFor="titulo-chamado">Título do chamado</Label>
                <Input id="titulo-chamado" maxLength={MAX_TITULO} value={novo.titulo} onChange={(e) => setNovo({ ...novo, titulo: e.target.value })} />
                <p className="text-right text-xs text-muted-foreground">{novo.titulo.length}/{MAX_TITULO}</p>
              </div>
              <div className="space-y-2">
                <Label htmlFor="descricao-chamado">Descrição do chamado</Label>
                <Textarea id="descricao-chamado" rows={5} value={novo.descricao} onChange={(e) => setNovo({ ...novo, descricao: e.target.value })} />
              </div>
              {erroEmissao && <p role="alert" className="text-sm text-destructive">{erroEmissao}</p>}
              <DialogFooter className="gap-2">
                <Button type="button" variant="outline" onClick={() => setEmitindo(false)}>Cancelar</Button>
                <Button type="submit" disabled={!(novo.unidadeId && novo.titulo.trim() && novo.descricao.trim()) || enviando}>
                  {enviando ? "Enviando…" : "Abrir chamado"}
                </Button>
              </DialogFooter>
            </form>
          )}
        </DialogContent>
      </Dialog>
    </div>
  );
}
