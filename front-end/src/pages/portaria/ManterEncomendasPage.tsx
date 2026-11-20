import { useEffect, useState, type FormEvent } from "react";
import { Ban, CalendarDays, CircleCheck, Filter, PackageCheck, Plus, TriangleAlert } from "lucide-react";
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
import { BuscaDeUnidade, manterDialogoComListaAberta } from "@/components/espacos/BuscaDeUnidade";
import { dataDeHoje, formatarDataHora } from "@/lib/datas";
import { fimDoDia, inicioDoDia } from "@/lib/instantes";
import { rotuloUnidade } from "@/lib/unidades";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { Pagina } from "@/services/comunicacao/tipos";
import { listarUnidades } from "@/services/espacos/unidadesService";
import type { UnidadeHabitacionalDetalhe } from "@/services/espacos/tipos";
import { atualizarStatusEncomenda, listarEncomendas, registrarEncomenda } from "@/services/portaria/encomendasService";
import {
  ROTULO_PORTE_ENCOMENDA, ROTULO_STATUS_ENCOMENDA,
  type Encomenda, type PorteEncomenda, type StatusEncomenda,
} from "@/services/portaria/encomendasTipos";

const TAMANHO_PAGINA = 10;
const MAX_DESCRICAO = 255;
/** Acima disso (ou com muitas quebras de linha) a descrição fica resumida no cartão e ganha "Ver detalhes". */
const LIMITE_DESCRICAO_RESUMIDA = 120;
const LIMITE_LINHAS_RESUMIDAS = 2;

const FILTROS_VAZIOS = { status: "" as StatusEncomenda | "", de: "", ate: "" };
const NOVA_VAZIA = { unidadeId: "", porte: "" as PorteEncomenda | "", descricao: "" };


function descricaoLonga(descricao: string | null): boolean {
  return Boolean(descricao) && (descricao!.length > LIMITE_DESCRICAO_RESUMIDA || descricao!.split("\n").length > LIMITE_LINHAS_RESUMIDAS);
}

function StatusBadge({ status }: { status: StatusEncomenda }) {
  const variante = status === "PENDENTE" ? "warning" : status === "ENTREGUE" ? "default" : "muted";
  return <Badge variant={variante}>{ROTULO_STATUS_ENCOMENDA[status]}</Badge>;
}

/**
 * Manter Encomendas (listagem, registro e atualização de status).
 * Todos os perfis consultam; o Morador vê só as encomendas das suas unidades.
 * Porteiro e Administrador registram e marcam a encomenda como entregue ou cancelada.
 * Entregue e cancelada são estados finais: só uma encomenda pendente pode mudar.
 */
export default function ManterEncomendasPage() {
  const { perfilAtivo } = useAuth();
  const podeGerir = perfilAtivo === "PORTEIRO" || perfilAtivo === "ADMINISTRADOR";

  const [pagina, setPagina] = useState<Pagina<Encomenda> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0); // muda a cada registro/alteração de status para refazer a consulta
  const [rascunho, setRascunho] = useState(FILTROS_VAZIOS);
  const [filtros, setFiltros] = useState(FILTROS_VAZIOS);
  const [erroFiltro, setErroFiltro] = useState("");
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  // Registro (Porteiro e Administrador)
  const [registrando, setRegistrando] = useState(false);
  const [unidades, setUnidades] = useState<UnidadeHabitacionalDetalhe[] | null>(null); // null: ainda carregando
  const [erroUnidades, setErroUnidades] = useState("");
  const [nova, setNova] = useState(NOVA_VAZIA);
  const [erroRegistro, setErroRegistro] = useState("");
  const [enviando, setEnviando] = useState(false);

  // Detalhes (todos os perfis)
  const [detalhe, setDetalhe] = useState<Encomenda | null>(null);

  // Atualização de status (Porteiro e Administrador)
  const [acao, setAcao] = useState<{ encomenda: Encomenda; status: "ENTREGUE" | "CANCELADA" } | null>(null);
  const [erroAcao, setErroAcao] = useState("");
  const [atualizando, setAtualizando] = useState(false);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas
    listarEncomendas({
      status: filtros.status || undefined,
      de: inicioDoDia(filtros.de),
      ate: fimDoDia(filtros.ate),
      page: numeroPagina,
      size: TAMANHO_PAGINA,
    })
      .then((resultado) => {
        if (!atual) return;
        // Última página ficou vazia (ex.: a única encomenda dela saiu do filtro): volta para a nova última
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

  function filtrar(evento: FormEvent) {
    evento.preventDefault();
    if (rascunho.de && rascunho.ate && rascunho.de > rascunho.ate) {
      setErroFiltro("A data inicial deve ser anterior ou igual à data final.");
      return;
    }
    setErroFiltro("");
    setFiltros(rascunho);
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  function limparFiltros() {
    setErroFiltro("");
    setRascunho(FILTROS_VAZIOS);
    setFiltros(FILTROS_VAZIOS);
    setNumeroPagina(0);
  }

  function abrirRegistro() {
    setNova(NOVA_VAZIA);
    setErroRegistro("");
    setErroUnidades("");
    setUnidades(null);
    setRegistrando(true);
    listarUnidades({ status: "ATIVO" })
      .then(setUnidades)
      .catch((e) => setErroUnidades(mensagem(e)));
  }

  async function registrar(evento: FormEvent) {
    evento.preventDefault();
    setErroRegistro("");
    setEnviando(true);
    try {
      const registrada = await registrarEncomenda({
        idUnidadeDestino: nova.unidadeId,
        porte: nova.porte || undefined,
        descricaoAdicional: nova.descricao.trim() || undefined,
      });
      setRegistrando(false);
      setSucesso(`Encomenda registrada para a unidade ${rotuloUnidade({ nome: registrada.unidadeDestinoNome, bloco: registrada.unidadeDestinoBloco })}.`);
      setNumeroPagina(0); // a mais recente aparece na primeira página
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroRegistro(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  function abrirAcao(encomenda: Encomenda, status: "ENTREGUE" | "CANCELADA") {
    setErroAcao("");
    setAcao({ encomenda, status });
  }

  async function confirmarAcao() {
    if (!acao) return;
    setAtualizando(true);
    setErroAcao("");
    try {
      const atualizada = await atualizarStatusEncomenda(acao.encomenda.id, acao.status);
      const unidade = rotuloUnidade({ nome: atualizada.unidadeDestinoNome, bloco: atualizada.unidadeDestinoBloco });
      setSucesso(acao.status === "ENTREGUE"
        ? `Encomenda da unidade ${unidade} marcada como entregue.`
        : `Encomenda da unidade ${unidade} cancelada.`);
      setAcao(null);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroAcao(mensagem(e));
    } finally {
      setAtualizando(false);
    }
  }

  const encomendas = pagina?.content ?? [];
  const entrega = acao?.status === "ENTREGUE";

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Portaria</p>
          <h1 className="font-display text-3xl font-semibold">Encomendas</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {podeGerir
              ? "Registre as encomendas recebidas e acompanhe as entregas."
              : perfilAtivo === "MORADOR"
                ? "Acompanhe as encomendas das suas unidades."
                : "Acompanhe as encomendas recebidas na portaria."}
          </p>
        </div>
        {podeGerir && <Button onClick={abrirRegistro}><Plus />Nova encomenda</Button>}
      </div>

      <form onSubmit={filtrar} className="flex flex-wrap items-end gap-4 border-b border-border pb-6">
        <span className="flex items-center gap-2 pb-2 text-sm text-muted-foreground"><Filter size={16} />Filtros</span>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-status" className="text-xs text-muted-foreground">Status</Label>
          <NativeSelect id="filtro-status" className="w-44" value={rascunho.status}
            onChange={(e) => setRascunho({ ...rascunho, status: e.target.value as StatusEncomenda | "" })}>
            <option value="">Todos</option>
            {(Object.keys(ROTULO_STATUS_ENCOMENDA) as StatusEncomenda[]).map((status) => (
              <option key={status} value={status}>{ROTULO_STATUS_ENCOMENDA[status]}</option>
            ))}
          </NativeSelect>
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-de" className="text-xs text-muted-foreground">De</Label>
          <Input id="filtro-de" type="date" className="w-44" max={dataDeHoje()} value={rascunho.de}
            onChange={(e) => setRascunho({ ...rascunho, de: e.target.value })} />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-ate" className="text-xs text-muted-foreground">Até</Label>
          <Input id="filtro-ate" type="date" className="w-44" value={rascunho.ate}
            onChange={(e) => setRascunho({ ...rascunho, ate: e.target.value })} />
        </div>
        <div className="flex gap-2">
          <Button type="submit">Filtrar</Button>
          <Button type="button" variant="ghost" onClick={limparFiltros}>Limpar</Button>
        </div>
        {erroFiltro && <p role="alert" className="w-full text-sm text-destructive">{erroFiltro}</p>}
      </form>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {pagina && encomendas.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhuma encomenda encontrada.</p>
      )}

      <ul className="grid gap-3" aria-label="Lista de encomendas">
        {encomendas.map((e) => {
          const unidade = rotuloUnidade({ nome: e.unidadeDestinoNome, bloco: e.unidadeDestinoBloco });
          const longa = descricaoLonga(e.descricaoAdicional);
          const podeAlterar = podeGerir && e.status === "PENDENTE";
          return (
            <li key={e.id}>
              <Card className={e.status === "PENDENTE" ? undefined : "opacity-80"}>
                <CardContent className="flex flex-wrap items-center gap-4 p-4 sm:p-5">
                  <div className="min-w-0 flex-1 space-y-2">
                    <div className="flex flex-wrap items-center gap-2">
                      <strong className="text-base">Unidade {unidade}</strong>
                      <StatusBadge status={e.status} />
                      {e.porte && <Badge variant="muted">Porte {ROTULO_PORTE_ENCOMENDA[e.porte].toLowerCase()}</Badge>}
                    </div>
                    {e.descricaoAdicional && (
                      <p className={`whitespace-pre-line text-sm [overflow-wrap:anywhere]${longa ? " line-clamp-2" : ""}`}>{e.descricaoAdicional}</p>
                    )}
                    <div className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-muted-foreground">
                      <span className="flex items-center gap-1.5"><CalendarDays size={14} />Recebida em {formatarDataHora(e.dataRecebimento)}</span>
                    </div>
                  </div>
                  {(longa || podeAlterar) && (
                    <div className="flex flex-wrap gap-2">
                      {longa && (
                        <Button variant="outline" size="sm" onClick={() => setDetalhe(e)} aria-label={`Ver detalhes da encomenda da unidade ${unidade}`}>
                          Ver detalhes
                        </Button>
                      )}
                      {podeAlterar && (
                        <>
                          <Button size="sm" onClick={() => abrirAcao(e, "ENTREGUE")} aria-label={`Marcar como entregue a encomenda da unidade ${unidade}`}>
                            <PackageCheck />Marcar como entregue
                          </Button>
                          <Button variant="outline" size="sm" className="text-destructive" onClick={() => abrirAcao(e, "CANCELADA")}
                            aria-label={`Cancelar a encomenda da unidade ${unidade}`}>
                            <Ban />Cancelar
                          </Button>
                        </>
                      )}
                    </div>
                  )}
                </CardContent>
              </Card>
            </li>
          );
        })}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={Boolean(detalhe)} onOpenChange={(aberto) => { if (!aberto) setDetalhe(null); }}>
        <DialogContent className="max-h-[90vh] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
          <DialogTitle>
            {detalhe ? `Encomenda da unidade ${rotuloUnidade({ nome: detalhe.unidadeDestinoNome, bloco: detalhe.unidadeDestinoBloco })}` : "Encomenda"}
          </DialogTitle>
          <DialogDescription>
            {detalhe ? `Recebida em ${formatarDataHora(detalhe.dataRecebimento)}` : "Detalhes da encomenda."}
          </DialogDescription>
          {detalhe && (
            <div className="min-w-0 space-y-4">
              <div className="flex flex-wrap items-center gap-2">
                <StatusBadge status={detalhe.status} />
                {detalhe.porte && <Badge variant="muted">Porte {ROTULO_PORTE_ENCOMENDA[detalhe.porte].toLowerCase()}</Badge>}
              </div>
              {detalhe.descricaoAdicional && <p className="whitespace-pre-line text-sm [overflow-wrap:anywhere]">{detalhe.descricaoAdicional}</p>}
            </div>
          )}
          <DialogFooter><Button variant="outline" onClick={() => setDetalhe(null)}>Fechar</Button></DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={registrando} onOpenChange={setRegistrando}>
        <DialogContent className="max-h-[90vh] w-[calc(100%-2rem)] overflow-y-auto rounded-lg" onEscapeKeyDown={manterDialogoComListaAberta}>
          <DialogTitle>Nova encomenda</DialogTitle>
          <DialogDescription>A encomenda é registrada como pendente, com a data e a hora atuais.</DialogDescription>

          {erroUnidades && <p role="alert" className="text-sm text-destructive">Não foi possível carregar as unidades: {erroUnidades}</p>}
          {!unidades && !erroUnidades && <p className="text-sm text-muted-foreground">Carregando…</p>}
          {unidades?.length === 0 && <p role="alert" className="text-sm text-destructive">Não há unidades habitacionais ativas cadastradas.</p>}

          {unidades && unidades.length > 0 && (
            <form onSubmit={registrar} className="space-y-4">
              <div className="space-y-2">
                <Label htmlFor="unidade-encomenda">Unidade habitacional</Label>
                <BuscaDeUnidade id="unidade-encomenda" unidades={unidades} valor={nova.unidadeId}
                  aoSelecionar={(id) => setNova((atual) => ({ ...atual, unidadeId: id }))} />
              </div>
              <div className="space-y-2">
                <Label htmlFor="porte-encomenda">Porte (opcional)</Label>
                <NativeSelect id="porte-encomenda" value={nova.porte} onChange={(e) => setNova({ ...nova, porte: e.target.value as PorteEncomenda | "" })}>
                  <option value="">Não informado</option>
                  {(Object.keys(ROTULO_PORTE_ENCOMENDA) as PorteEncomenda[]).map((porte) => (
                    <option key={porte} value={porte}>{ROTULO_PORTE_ENCOMENDA[porte]}</option>
                  ))}
                </NativeSelect>
              </div>
              <div className="space-y-2">
                <Label htmlFor="descricao-encomenda">Descrição adicional (opcional)</Label>
                <Textarea id="descricao-encomenda" rows={3} maxLength={MAX_DESCRICAO} value={nova.descricao}
                  onChange={(e) => setNova({ ...nova, descricao: e.target.value })} />
                <p className="text-right text-xs text-muted-foreground">{nova.descricao.length}/{MAX_DESCRICAO}</p>
              </div>
              {erroRegistro && <p role="alert" className="text-sm text-destructive">{erroRegistro}</p>}
              <DialogFooter className="gap-2">
                <Button type="button" variant="outline" onClick={() => setRegistrando(false)}>Cancelar</Button>
                <Button type="submit" disabled={!nova.unidadeId || enviando}>{enviando ? "Registrando…" : "Registrar encomenda"}</Button>
              </DialogFooter>
            </form>
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(acao)} onOpenChange={(aberto) => { if (!aberto) setAcao(null); }}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>{entrega ? "Confirmar entrega?" : "Cancelar encomenda?"}</DialogTitle>
          <DialogDescription>
            {acao && (
              <>
                A encomenda da unidade {rotuloUnidade({ nome: acao.encomenda.unidadeDestinoNome, bloco: acao.encomenda.unidadeDestinoBloco })} será
                marcada como {entrega ? "entregue" : "cancelada"}. Esta ação não pode ser desfeita: depois disso o status não pode mais ser alterado.
              </>
            )}
          </DialogDescription>
          {erroAcao && <p role="alert" className="text-sm text-destructive">{erroAcao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setAcao(null)}>Voltar</Button>
            <Button variant={entrega ? "default" : "destructive"} disabled={atualizando} onClick={confirmarAcao}>
              {entrega ? <PackageCheck /> : <Ban />}{entrega ? "Confirmar entrega" : "Confirmar cancelamento"}
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
