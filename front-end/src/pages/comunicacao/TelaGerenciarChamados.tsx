import { useEffect, useState } from "react";
import { CalendarDays, CircleCheck, Home, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { CampoDeFiltro, Filtros } from "@/components/ui/filtros";
import { Paginacao } from "@/components/ui/paginacao";
import { formatarDataHora } from "@/lib/datas";
import { useRequisicaoAtual } from "@/lib/useRequisicaoAtual";
import { mensagemDeErro as mensagem } from "@/services/api";
import {
  atualizarStatusChamado, buscarChamado, listarChamados, listarStatusDisponiveis,
} from "@/services/comunicacao/chamadosService";
import { ROTULO_STATUS_CHAMADO } from "@/services/comunicacao/tipos";
import type { Chamado, ChamadoResumo, Pagina, StatusChamado } from "@/services/comunicacao/tipos";
import { TelaEmitirChamado } from "./TelaEmitirChamado";

const TAMANHO_PAGINA = 10;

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
export default function TelaGerenciarChamados() {
  const { perfilAtivo } = useAuth();
  const ehEquipe = perfilAtivo !== "MORADOR";

  const [pagina, setPagina] = useState<Pagina<ChamadoResumo> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0); // muda a cada alteração de status para refazer a consulta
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
  const novaRequisicaoDeDetalhe = useRequisicaoAtual();

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas enquanto o usuário digita
    setErroLista("");
    listarChamados({
      titulo: filtros.titulo.trim(),
      de: filtros.de,
      ate: filtros.ate,
      page: numeroPagina,
      size: TAMANHO_PAGINA,
    })
      .then((resultado) => { if (atual) setPagina(resultado); })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [filtros, numeroPagina, recarga]);

  function alterarFiltro(alteracao: Partial<typeof filtros>) {
    setFiltros({ ...filtros, ...alteracao });
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  /** As opções têm erro próprio: falhar aqui não pode parecer que o chamado não carregou. */
  async function carregarOpcoes(id: string, ehAtual: () => boolean) {
    setStatusDisponiveis(null);
    setErroOpcoes("");
    try {
      const opcoes = await listarStatusDisponiveis(id);
      if (ehAtual()) setStatusDisponiveis(opcoes);
    } catch (e) {
      if (ehAtual()) setErroOpcoes(mensagem(e));
    }
  }

  async function abrirDetalhe(id: string) {
    const ehAtual = novaRequisicaoDeDetalhe();
    setAberto(true);
    setDetalhe(null);
    setErroDetalhe("");
    setErroStatus("");
    setErroOpcoes("");
    setNovoStatus("");
    setStatusDisponiveis(null);
    try {
      const chamado = await buscarChamado(id);
      if (!ehAtual()) return;
      setDetalhe(chamado);
    } catch (e) {
      if (ehAtual()) setErroDetalhe(mensagem(e));
      return;
    }
    // Só a equipe altera status: o morador nem chega a pedir as opções
    if (ehEquipe) await carregarOpcoes(id, ehAtual);
  }

  function fecharDetalhe() {
    if (atualizando) return;
    novaRequisicaoDeDetalhe();
    setAberto(false);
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
      await carregarOpcoes(atualizado.id, novaRequisicaoDeDetalhe());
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
        {!ehEquipe && <TelaEmitirChamado aoEmitir={(mensagemDeSucesso) => { setSucesso(mensagemDeSucesso); setRecarga((contador) => contador + 1); }} />}
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-titulo" rotulo="Título" className="sm:w-56">
          <Input id="filtro-titulo" value={filtros.titulo} onChange={(e) => alterarFiltro({ titulo: e.target.value })} />
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-de" rotulo="De" className="sm:w-44">
          <Input id="filtro-de" type="date" value={filtros.de} onChange={(e) => alterarFiltro({ de: e.target.value })} />
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-ate" rotulo="Até" className="sm:w-44">
          <Input id="filtro-ate" type="date" value={filtros.ate} onChange={(e) => alterarFiltro({ ate: e.target.value })} />
        </CampoDeFiltro>
      </Filtros>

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

      <Dialog open={aberto} onOpenChange={(estaAberto) => { if (!estaAberto) fecharDetalhe(); }}>
        <DialogContent>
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
                  <Button variant="outline" size="sm" onClick={() => carregarOpcoes(detalhe.id, novaRequisicaoDeDetalhe())}>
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

          <DialogFooter><Button variant="outline" onClick={fecharDetalhe} disabled={atualizando}>Fechar</Button></DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
