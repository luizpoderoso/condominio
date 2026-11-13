import { useCallback, useEffect, useState, type FormEvent } from "react";
import { CalendarDays, CircleCheck, Filter, Home, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Paginacao } from "@/components/ui/paginacao";
import { formatarDataHora } from "@/lib/datas";
import { mensagemDeErro as mensagem } from "@/services/api";
import {
  atualizarStatusChamado, buscarChamado, listarChamados, listarStatusDisponiveis,
} from "@/services/comunicacao/chamadosService";
import { ROTULO_STATUS_CHAMADO } from "@/services/comunicacao/tipos";
import type { Chamado, ChamadoResumo, Pagina, StatusChamado } from "@/services/comunicacao/tipos";

const TAMANHO_PAGINA = 10;

const FILTROS_VAZIOS = { titulo: "", de: "", ate: "" };

function StatusBadge({ status }: { status: StatusChamado }) {
  const variante = status === "ABERTO" ? "warning" : status === "EM_ANDAMENTO" ? "default" : "muted";
  return <Badge variant={variante}>{ROTULO_STATUS_CHAMADO[status]}</Badge>;
}

/**
 * UC — Gerenciar Chamados (listagem, consulta e atualização de status).
 * O Morador vê só os chamados das suas unidades e apenas consulta. Porteiro, Síndico e
 * Administrador veem todos e alteram o status (RNC16 a RNC22).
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
  const [novoStatus, setNovoStatus] = useState<StatusChamado | "">("");
  const [erroStatus, setErroStatus] = useState("");
  const [atualizando, setAtualizando] = useState(false);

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

  async function abrirDetalhe(id: string) {
    setAberto(true);
    setDetalhe(null);
    setErroDetalhe("");
    setErroStatus("");
    setNovoStatus("");
    setStatusDisponiveis(null);
    try {
      setDetalhe(await buscarChamado(id));
      // Só a equipe altera status: o morador nem chega a pedir as opções
      if (ehEquipe) setStatusDisponiveis(await listarStatusDisponiveis(id));
    } catch (e) {
      setErroDetalhe(mensagem(e));
    }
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
      setRecarga((n) => n + 1);
      setStatusDisponiveis(await listarStatusDisponiveis(atualizado.id));
    } catch (e) {
      setErroStatus(mensagem(e));
    } finally {
      setAtualizando(false);
    }
  }

  const chamados = pagina?.content ?? [];

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-widest text-primary">Comunicação</p>
        <h1 className="font-display text-3xl font-semibold">Chamados de manutenção</h1>
        <p className="mt-1 text-sm text-muted-foreground">
          {ehEquipe ? "Acompanhe e atualize os chamados abertos pelos moradores." : "Acompanhe os chamados das suas unidades."}
        </p>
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
        {chamados.map((c) => (
          <li key={c.id}>
            <Card className={c.status === "FINALIZADO" || c.status === "CANCELADO" ? "opacity-80" : undefined}>
              <CardContent className="flex flex-wrap items-center gap-4 p-4 sm:p-5">
                <div className="min-w-0 flex-1 space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <strong className="text-base">{c.titulo}</strong>
                    <StatusBadge status={c.status} />
                  </div>
                  <div className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-muted-foreground">
                    <span className="flex items-center gap-1.5"><CalendarDays size={14} />{formatarDataHora(c.dataAbertura)}</span>
                    <span className="flex items-center gap-1.5"><Home size={14} />{c.nomeUnidade} – Bloco {c.blocoUnidade}</span>
                  </div>
                </div>
                <Button variant="outline" size="sm" onClick={() => abrirDetalhe(c.id)}>Ver detalhes</Button>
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
                  {detalhe.historico.map((h) => (
                    <li key={`${h.statusRegistrado}-${h.dataAlteracao}`}>
                      <strong>{ROTULO_STATUS_CHAMADO[h.statusRegistrado]}</strong>{" "}
                      <span className="text-muted-foreground">em {formatarDataHora(h.dataAlteracao)}</span>
                    </li>
                  ))}
                </ol>
              </div>

              {ehEquipe && statusDisponiveis !== null && (
                statusDisponiveis.length > 0 ? (
                  <div className="space-y-2 rounded-lg bg-muted p-4">
                    <Label htmlFor="novo-status">Novo status</Label>
                    <div className="flex flex-wrap gap-2">
                      <NativeSelect id="novo-status" className="w-56" value={novoStatus} onChange={(e) => setNovoStatus(e.target.value as StatusChamado | "")}>
                        <option value="">Selecione…</option>
                        {statusDisponiveis.map((s) => <option key={s} value={s}>{ROTULO_STATUS_CHAMADO[s]}</option>)}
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
    </div>
  );
}
