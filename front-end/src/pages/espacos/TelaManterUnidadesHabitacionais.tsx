import { useEffect, useState, type FormEvent } from "react";
import { Ban, CircleCheck, House, Plus, RotateCcw, Search, TriangleAlert } from "lucide-react";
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
import { mensagemDeErro as mensagem } from "@/services/api";
import { ativarUnidade, cadastrarUnidade, inativarUnidade, listarUnidades } from "@/services/espacos/unidadesService";
import type { StatusAtividade, UnidadeHabitacionalDetalhe } from "@/services/espacos/tipos";
import type { Pagina } from "@/services/comunicacao/tipos";

/** 12 cartões fecham linhas completas na grade de 2 ou 3 colunas. */
const TAMANHO_PAGINA = 12;
/** Tamanhos máximos dos campos da Unidade Habitacional. */
const MAX_NOME = 10;
const MAX_BLOCO = 20;

type Alteracao = { unidade: UnidadeHabitacionalDetalhe; operacao: "ativar" | "inativar" };

/**
 * Manter Unidades Habitacionais e Visualizar Unidades Habitacionais.
 * Porteiro, Síndico e Administrador consultam a listagem e os detalhes; só Síndico e
 * Administrador cadastram, inativam e reativam unidades.
 */
export default function TelaManterUnidadesHabitacionais() {
  const { perfilAtivo } = useAuth();
  const podeGerenciar = perfilAtivo === "SINDICO" || perfilAtivo === "ADMINISTRADOR";

  const [pagina, setPagina] = useState<Pagina<UnidadeHabitacionalDetalhe> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [filtros, setFiltros] = useState({ busca: "", status: "" as StatusAtividade | "" });
  const [recarga, setRecarga] = useState(0); // muda a cada cadastro/alteração para refazer a consulta
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [cadastrando, setCadastrando] = useState(false);
  const [nova, setNova] = useState({ nome: "", bloco: "" });
  const [erroCadastro, setErroCadastro] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [alteracao, setAlteracao] = useState<Alteracao | null>(null);
  const [erroAlteracao, setErroAlteracao] = useState("");
  const [enviandoAlteracao, setEnviandoAlteracao] = useState(false);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas enquanto o usuário digita
    listarUnidades({ busca: filtros.busca.trim(), status: filtros.status || undefined, page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => {
        if (!atual) return;
        // A última página ficou vazia (ex.: a unidade saiu do filtro de status): volta para a nova última página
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

  function abrirCadastro() {
    setNova({ nome: "", bloco: "" });
    setErroCadastro("");
    setCadastrando(true);
  }

  async function cadastrar(evento: FormEvent) {
    evento.preventDefault();
    setErroCadastro("");
    setEnviando(true);
    try {
      const unidade = await cadastrarUnidade({ nome: nova.nome.trim(), bloco: nova.bloco.trim() });
      setCadastrando(false);
      setSucesso(`Unidade ${unidade.nome} do bloco ${unidade.bloco} cadastrada.`);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroCadastro(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  function abrirAlteracao(unidade: UnidadeHabitacionalDetalhe, operacao: Alteracao["operacao"]) {
    setErroAlteracao("");
    setAlteracao({ unidade, operacao });
  }

  async function confirmarAlteracao() {
    if (!alteracao) return;
    const { unidade, operacao } = alteracao;
    setEnviandoAlteracao(true);
    try {
      if (operacao === "inativar") {
        await inativarUnidade(unidade.id);
        setSucesso(`Unidade ${unidade.nome} do bloco ${unidade.bloco} inativada. Ela não poderá solicitar novas reservas.`);
      } else {
        await ativarUnidade(unidade.id);
        setSucesso(`Unidade ${unidade.nome} do bloco ${unidade.bloco} reativada.`);
      }
      setAlteracao(null);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroAlteracao(mensagem(e));
    } finally {
      setEnviandoAlteracao(false);
    }
  }

  const unidades = pagina?.content;
  const podeCadastrar = nova.nome.trim() !== "" && nova.bloco.trim() !== "" && !enviando;
  const inativando = alteracao?.operacao === "inativar";

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Espaços</p>
          <h1 className="font-display text-3xl font-semibold">Unidades habitacionais</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {podeGerenciar ? "Cadastre, inative e reative as unidades do condomínio." : "Consulte as unidades do condomínio."}
          </p>
        </div>
        {podeGerenciar && <Button onClick={abrirCadastro}><Plus />Nova unidade</Button>}
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-busca" rotulo="Unidade ou bloco" className="sm:w-56">
          <div className="relative">
            <Search size={14} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <Input id="filtro-busca" className="pl-8" placeholder="Ex.: 101 ou Bloco A" value={filtros.busca}
              onChange={(e) => alterarFiltros({ ...filtros, busca: e.target.value })} />
          </div>
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-status" rotulo="Status" className="sm:w-40">
          <NativeSelect id="filtro-status" value={filtros.status}
            onChange={(e) => alterarFiltros({ ...filtros, status: e.target.value as StatusAtividade | "" })}>
            <option value="">Todas</option>
            <option value="ATIVO">Ativas</option>
            <option value="INATIVO">Inativas</option>
          </NativeSelect>
        </CampoDeFiltro>
      </Filtros>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {unidades && unidades.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhuma unidade habitacional encontrada.</p>
      )}

      <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3" aria-label="Lista de unidades habitacionais">
        {unidades?.map((unidade) => (
          <li key={unidade.id}>
            <Card className={unidade.statusAtividade === "INATIVO" ? "h-full opacity-70" : "h-full"}>
              <CardContent className="flex h-full flex-col gap-3 p-4 sm:p-5">
                <div className="flex items-start gap-3">
                  <div className="grid size-10 shrink-0 place-items-center rounded-lg bg-accent text-accent-foreground"><House size={18} /></div>
                  <div className="min-w-0">
                    <strong className="block text-base">Unidade {unidade.nome}</strong>
                    <span className="text-sm text-muted-foreground">Bloco {unidade.bloco}</span>
                  </div>
                </div>
                <div className="flex flex-wrap gap-2">
                  {unidade.statusAtividade === "ATIVO"
                    ? <Badge><CircleCheck />Ativa</Badge>
                    : <Badge variant="muted"><Ban />Inativa</Badge>}
                  {unidade.statusInadimplencia === "INADIMPLENTE"
                    ? <Badge variant="warning"><TriangleAlert />Inadimplente</Badge>
                    : <Badge variant="muted">Adimplente</Badge>}
                </div>
                {podeGerenciar && (
                  <div className="mt-auto flex justify-end pt-1">
                    {unidade.statusAtividade === "ATIVO" ? (
                      <Button variant="outline" size="sm" className="text-destructive" onClick={() => abrirAlteracao(unidade, "inativar")}
                        aria-label={`Inativar unidade ${unidade.nome} do bloco ${unidade.bloco}`}>
                        <Ban />Inativar
                      </Button>
                    ) : (
                      <Button variant="outline" size="sm" onClick={() => abrirAlteracao(unidade, "ativar")}
                        aria-label={`Reativar unidade ${unidade.nome} do bloco ${unidade.bloco}`}>
                        <RotateCcw />Reativar
                      </Button>
                    )}
                  </div>
                )}
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={cadastrando} onOpenChange={setCadastrando}>
        <DialogContent>
          <DialogTitle>Nova unidade habitacional</DialogTitle>
          <DialogDescription>A unidade é cadastrada como ativa e adimplente. Nome e bloco não podem se repetir.</DialogDescription>
          <form onSubmit={cadastrar} className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="nome-unidade">Nome da unidade</Label>
              <Input id="nome-unidade" placeholder="Ex.: 101" maxLength={MAX_NOME} value={nova.nome}
                onChange={(e) => setNova({ ...nova, nome: e.target.value })} />
              <p className="text-right text-xs text-muted-foreground">{nova.nome.length}/{MAX_NOME}</p>
            </div>
            <div className="space-y-2">
              <Label htmlFor="bloco-unidade">Bloco</Label>
              <Input id="bloco-unidade" placeholder="Ex.: A" maxLength={MAX_BLOCO} value={nova.bloco}
                onChange={(e) => setNova({ ...nova, bloco: e.target.value })} />
              <p className="text-right text-xs text-muted-foreground">{nova.bloco.length}/{MAX_BLOCO}</p>
            </div>
            {erroCadastro && <p role="alert" className="text-sm text-destructive">{erroCadastro}</p>}
            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={() => setCadastrando(false)}>Cancelar</Button>
              <Button type="submit" disabled={!podeCadastrar}>{enviando ? "Cadastrando…" : "Cadastrar"}</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(alteracao)} onOpenChange={(aberto) => { if (!aberto && !enviandoAlteracao) setAlteracao(null); }}>
        <DialogContent>
          {inativando && <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>}
          <DialogTitle>{inativando ? "Inativar unidade?" : "Reativar unidade?"}</DialogTitle>
          <DialogDescription>
            {alteracao && (inativando
              ? <>A unidade {alteracao.unidade.nome} do bloco {alteracao.unidade.bloco} não poderá solicitar novas reservas. Não é possível inativar enquanto houver reservas ativas de hoje em diante. O histórico e os vínculos dos moradores são preservados, e ela pode ser reativada depois.</>
              : <>A unidade {alteracao.unidade.nome} do bloco {alteracao.unidade.bloco} voltará a poder solicitar reservas.</>)}
          </DialogDescription>
          {erroAlteracao && <p role="alert" className="text-sm text-destructive">{erroAlteracao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setAlteracao(null)} disabled={enviandoAlteracao}>Voltar</Button>
            {inativando
              ? <Button variant="destructive" onClick={confirmarAlteracao} disabled={enviandoAlteracao}><Ban />Confirmar inativação</Button>
              : <Button onClick={confirmarAlteracao} disabled={enviandoAlteracao}><RotateCcw />Confirmar reativação</Button>}
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
