import { useEffect, useState, type FormEvent } from "react";
import { Home, Link2, Plus, Search, TriangleAlert, X } from "lucide-react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { BuscaDeUnidade, manterDialogoComListaAberta } from "@/components/espacos/BuscaDeUnidade";
import { rotuloUnidade } from "@/lib/unidades";
import { Label } from "@/components/ui/label";
import { CampoDeFiltro, Filtros } from "@/components/ui/filtros";
import { Paginacao } from "@/components/ui/paginacao";
import { useRequisicaoAtual } from "@/lib/useRequisicaoAtual";
import { iniciais } from "@/lib/utils";
import { mensagemDeErro as mensagem } from "@/services/api";
import { listarOpcoesDeUnidades } from "@/services/espacos/unidadesService";
import type { UnidadeHabitacionalDetalhe } from "@/services/espacos/tipos";
import { buscarUsuario, listarUsuarios } from "@/services/identidade/usuariosService";
import { adicionarVinculo, removerVinculo } from "@/services/identidade/vinculosService";
import type { Usuario, VinculoHabitacional } from "@/services/identidade/tipos";
import type { Pagina } from "@/services/comunicacao/tipos";

const TAMANHO_PAGINA = 10;


/** Gerenciar Vínculos a Unidade Habitacional: lista os moradores ativos e adiciona ou remove seus vínculos. */
export default function TelaGerenciarVinculosAUnidade() {
  const [pagina, setPagina] = useState<Pagina<Usuario> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [busca, setBusca] = useState("");
  const [erroLista, setErroLista] = useState("");

  const [unidades, setUnidades] = useState<UnidadeHabitacionalDetalhe[]>([]);
  const [erroUnidades, setErroUnidades] = useState("");

  const [gerenciando, setGerenciando] = useState<Usuario | null>(null);
  const [detalhe, setDetalhe] = useState<Usuario | null>(null);
  const [erroDetalhe, setErroDetalhe] = useState("");
  const [novaUnidade, setNovaUnidade] = useState("");
  const [removendo, setRemovendo] = useState<VinculoHabitacional | null>(null);
  const [erroVinculo, setErroVinculo] = useState("");
  const [enviando, setEnviando] = useState(false);
  const novaRequisicaoDeDetalhe = useRequisicaoAtual();

  useEffect(() => {
    let atual = true;
    listarUsuarios({ busca: busca.trim(), status: "ATIVO", papel: "MORADOR", page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => { if (atual) { setErroLista(""); setPagina(resultado); } })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [busca, numeroPagina]);

  function alterarBusca(texto: string) {
    setBusca(texto);
    setNumeroPagina(0); // outra busca, outra lista: volta para a primeira página
  }

  // Todas as unidades, sem paginação: alimentam o campo de escolha de unidade do vínculo
  useEffect(() => {
    listarOpcoesDeUnidades()
      .then(setUnidades)
      .catch((e) => setErroUnidades(mensagem(e)));
  }, []);

  const moradores = pagina?.content;
  const unidadePorId = new Map(unidades.map((unidade) => [unidade.id, unidade]));
  const vinculos = detalhe?.vinculos ?? [];
  const unidadesDisponiveis = unidades
    .filter((unidade) => unidade.statusAtividade === "ATIVO" && !vinculos.some((vinculo) => vinculo.idUnidade === unidade.id))
    .sort((a, b) => rotuloUnidade(a).localeCompare(rotuloUnidade(b), "pt-BR", { numeric: true }));
  const selecionadaInadimplente = unidadePorId.get(novaUnidade)?.statusInadimplencia === "INADIMPLENTE";

  async function abrirGerenciamento(morador: Usuario) {
    const ehAtual = novaRequisicaoDeDetalhe();
    setGerenciando(morador);
    setDetalhe(null);
    setErroDetalhe("");
    setNovaUnidade("");
    setRemovendo(null);
    setErroVinculo("");
    try {
      const usuario = await buscarUsuario(morador.id);
      if (ehAtual()) setDetalhe(usuario);
    } catch (e) {
      if (ehAtual()) setErroDetalhe(mensagem(e));
    }
  }

  function fecharGerenciamento() {
    if (enviando) return;
    novaRequisicaoDeDetalhe();
    setGerenciando(null);
  }

  async function alterarVinculo(operacao: () => Promise<void>) {
    if (!detalhe) return;
    setErroVinculo("");
    setEnviando(true);
    try {
      await operacao();
      setDetalhe(await buscarUsuario(detalhe.id));
      setNovaUnidade("");
      setRemovendo(null);
    } catch (e) {
      setErroVinculo(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  function confirmarAdicao(evento: FormEvent) {
    evento.preventDefault();
    if (!detalhe || !novaUnidade) return;
    const idUnidade = novaUnidade;
    void alterarVinculo(() => adicionarVinculo(detalhe.id, idUnidade));
  }

  function confirmarRemocao() {
    if (!removendo) return;
    const { id } = removendo;
    void alterarVinculo(() => removerVinculo(id));
  }

  const unidadeDoVinculo = (v: VinculoHabitacional) => unidadePorId.get(v.idUnidade);
  const nomeDoVinculo = (v: VinculoHabitacional) => {
    const unidade = unidadeDoVinculo(v);
    return unidade ? rotuloUnidade(unidade) : "Unidade não identificada";
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-semibold">Vínculos habitacionais</h1>
        <p className="mt-1 text-sm text-muted-foreground">Gerencie as unidades habitacionais a que cada morador ativo está vinculado.</p>
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-busca" rotulo="Nome" className="sm:w-56">
          <div className="relative">
            <Search size={14} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <Input id="filtro-busca" className="pl-8" placeholder="Ex.: Maria" value={busca}
              onChange={(e) => alterarBusca(e.target.value)} />
          </div>
        </CampoDeFiltro>
      </Filtros>

      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {moradores && moradores.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhum morador ativo encontrado.</p>
      )}

      <ul className="grid gap-3 sm:grid-cols-2" aria-label="Lista de moradores">
        {moradores?.map((morador) => (
          <li key={morador.id}>
            <Card className="h-full">
              <CardContent className="flex h-full flex-wrap items-center gap-3 p-4 sm:p-5">
                <div className="grid size-10 shrink-0 place-items-center rounded-full bg-secondary text-sm font-semibold text-secondary-foreground">
                  {iniciais(morador.nomeCompleto)}
                </div>
                <div className="min-w-0 flex-1">
                  <strong className="block truncate text-base">{morador.nomeCompleto}</strong>
                  <span className="block truncate text-sm text-muted-foreground">{morador.email}</span>
                </div>
                <Button variant="outline" size="sm" onClick={() => abrirGerenciamento(morador)}
                  aria-label={`Gerenciar vínculos de ${morador.nomeCompleto}`}>
                  <Link2 />Gerenciar vínculos
                </Button>
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={Boolean(gerenciando)} onOpenChange={(aberto) => { if (!aberto) fecharGerenciamento(); }}>
        <DialogContent onEscapeKeyDown={manterDialogoComListaAberta}>
          <DialogTitle>Vínculos de {gerenciando?.nomeCompleto}</DialogTitle>
          <DialogDescription>Unidades habitacionais a que o morador está vinculado.</DialogDescription>

          {erroDetalhe && <p role="alert" className="text-sm text-destructive">{erroDetalhe}</p>}
          {erroUnidades && <p role="alert" className="text-sm text-destructive">{erroUnidades}</p>}
          {!detalhe && !erroDetalhe && <p className="text-sm text-muted-foreground">Carregando…</p>}

          {detalhe && (
            <div className="space-y-4">
              {vinculos.length > 0 ? (
                <ul className="grid gap-2" aria-label="Vínculos do morador">
                  {vinculos.map((vinculo) => {
                    const unidade = unidadeDoVinculo(vinculo);
                    return (
                      <li key={vinculo.id} className="flex flex-wrap items-center gap-2 rounded-lg border border-border px-3 py-2 text-sm">
                        <Home size={16} className="text-muted-foreground" />
                        <span className="font-medium">{nomeDoVinculo(vinculo)}</span>
                        {unidade?.statusAtividade === "INATIVO" && <Badge variant="muted">Inativa</Badge>}
                        {unidade?.statusInadimplencia === "INADIMPLENTE" && <Badge variant="warning">Inadimplente</Badge>}
                        <button type="button" className="cursor-pointer ml-auto rounded p-1 text-muted-foreground hover:bg-muted hover:text-destructive disabled:cursor-not-allowed disabled:opacity-50"
                          aria-label={`Remover vínculo com ${nomeDoVinculo(vinculo)}`} disabled={enviando}
                          onClick={() => { setErroVinculo(""); setRemovendo(vinculo); }}>
                          <X className="size-4" />
                        </button>
                      </li>
                    );
                  })}
                </ul>
              ) : (
                <p className="text-sm text-muted-foreground">Nenhum vínculo habitacional.</p>
              )}

              {removendo && (
                <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-destructive/50 p-3 text-sm">
                  <span>Remover o vínculo de {detalhe.nomeCompleto} com <strong>{nomeDoVinculo(removendo)}</strong>?</span>
                  <div className="flex gap-2">
                    <Button variant="outline" size="sm" onClick={() => setRemovendo(null)} disabled={enviando}>Não</Button>
                    <Button variant="destructive" size="sm" onClick={confirmarRemocao} disabled={enviando}>
                      {enviando ? "Removendo…" : "Sim, remover"}
                    </Button>
                  </div>
                </div>
              )}

              {!erroUnidades && unidadesDisponiveis.length === 0 && (
                <p className="text-sm text-muted-foreground">Não há outras unidades habitacionais ativas para vincular.</p>
              )}

              {unidadesDisponiveis.length > 0 && (
                <form onSubmit={confirmarAdicao} className="space-y-1.5">
                  <Label htmlFor="nova-unidade" className="text-xs text-muted-foreground">Adicionar unidade</Label>
                  <div className="flex flex-wrap items-start gap-2">
                    <div className="min-w-0 flex-1 basis-56">
                      {/* key: depois de adicionar ou remover um vínculo, o campo volta vazio */}
                      <BuscaDeUnidade key={`${detalhe.id}-${vinculos.length}`} id="nova-unidade"
                        unidades={unidadesDisponiveis} valor={novaUnidade} aoSelecionar={setNovaUnidade}
                        detalheDaSugestao={(unidade) => unidade.statusInadimplencia === "INADIMPLENTE" && <Badge variant="warning">Inadimplente</Badge>} />
                    </div>
                    <Button type="submit" variant="outline" disabled={!novaUnidade || enviando}>
                      <Plus />{enviando && !removendo ? "Adicionando…" : "Adicionar"}
                    </Button>
                  </div>
                </form>
              )}

              {selecionadaInadimplente && (
                <Alert variant="warning">
                  <TriangleAlert className="size-4" />
                  <AlertTitle>Unidade inadimplente</AlertTitle>
                  <AlertDescription>Esta unidade habitacional possui pendências financeiras.</AlertDescription>
                </Alert>
              )}

              {erroVinculo && <p role="alert" className="text-sm text-destructive">{erroVinculo}</p>}
            </div>
          )}

          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={fecharGerenciamento} disabled={enviando}>Fechar</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
