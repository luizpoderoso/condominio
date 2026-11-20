import { useCallback, useEffect, useState, type FormEvent } from "react";
import { ArrowRight, Ban, CalendarDays, CircleCheck, Filter, Megaphone, Plus, TriangleAlert, User } from "lucide-react";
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
import { formatarDataCurta, formatarDataHora } from "@/lib/datas";
import { cn } from "@/lib/utils";
import { mensagemDeErro as mensagem } from "@/services/api";
import { inativarComunicado, listarComunicados, publicarComunicado } from "@/services/comunicacao/comunicadosService";
import type { Comunicado, Pagina, StatusComunicado } from "@/services/comunicacao/tipos";

const TAMANHO_PAGINA = 10;
const MAX_TITULO = 100;

function StatusBadge({ status }: { status: StatusComunicado }) {
  return status === "ATIVO"
    ? <Badge><CircleCheck />Ativo</Badge>
    : <Badge variant="muted"><Ban />Inativo</Badge>;
}

/**
 * Manter Comunicados (listagem, consulta, publicação e inativação).
 * Todos os perfis leem os comunicados; só Síndico e Administrador publicam, inativam
 * e enxergam os inativos.
 */
export default function ManterComunicadosPage() {
  const { perfilAtivo } = useAuth();
  const podeGerenciar = perfilAtivo === "SINDICO" || perfilAtivo === "ADMINISTRADOR";

  const [pagina, setPagina] = useState<Pagina<Comunicado> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0); // muda a cada publicação/inativação para refazer a consulta
  const [filtros, setFiltros] = useState({ status: "ATIVO" as StatusComunicado, de: "", ate: "" });
  const [aba, setAba] = useState<"mural" | "gerenciar">("mural");
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [publicando, setPublicando] = useState(false);
  const [novo, setNovo] = useState({ titulo: "", conteudo: "" });
  const [erroPublicacao, setErroPublicacao] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [paraLer, setParaLer] = useState<Comunicado | null>(null);
  const [paraInativar, setParaInativar] = useState<Comunicado | null>(null);
  const [erroInativacao, setErroInativacao] = useState("");

  const carregar = useCallback(async () => {
    try {
      setErroLista("");
      setPagina(await listarComunicados({
        status: podeGerenciar ? filtros.status : undefined,
        de: filtros.de,
        ate: filtros.ate,
        page: numeroPagina,
        size: TAMANHO_PAGINA,
      }));
    } catch (e) {
      setPagina(null);
      setErroLista(mensagem(e));
    }
  }, [filtros, numeroPagina, podeGerenciar]);

  useEffect(() => { carregar(); }, [carregar, recarga]);

  function alterarFiltro(alteracao: Partial<typeof filtros>) {
    setFiltros({ ...filtros, ...alteracao });
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  function abrirPublicacao() {
    setNovo({ titulo: "", conteudo: "" });
    setErroPublicacao("");
    setPublicando(true);
  }

  async function publicar(evento: FormEvent) {
    evento.preventDefault();
    setErroPublicacao("");
    setEnviando(true);
    try {
      await publicarComunicado({ titulo: novo.titulo.trim(), conteudo: novo.conteudo.trim() });
      setPublicando(false);
      setSucesso("Comunicado publicado.");
      // O novo comunicado é o mais recente e está ativo: mostra a lista a partir dele
      setFiltros({ ...filtros, status: "ATIVO" });
      setNumeroPagina(0);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroPublicacao(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  async function confirmarInativacao() {
    if (!paraInativar) return;
    try {
      await inativarComunicado(paraInativar.id);
      setParaInativar(null);
      setSucesso("Comunicado inativado. Ele deixa de aparecer para moradores e porteiros.");
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroInativacao(mensagem(e));
    }
  }

  const podePublicar = novo.titulo.trim() !== "" && novo.conteudo.trim() !== "" && !enviando;
  const comunicados = pagina?.content ?? [];
  const noMural = !podeGerenciar || aba === "mural";
  // O mais recente ganha destaque, só na primeira página da lista de ativos
  const listandoAtivos = !podeGerenciar || filtros.status === "ATIVO";
  const destaque = noMural && listandoAtivos && numeroPagina === 0 ? comunicados[0] : undefined;
  const demais = destaque ? comunicados.slice(1) : comunicados;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Comunicação</p>
          <h1 className="font-display text-3xl font-semibold">Comunicados</h1>
          <p className="mt-1 text-sm text-muted-foreground">Informações oficiais publicadas pela administração do condomínio.</p>
        </div>
        {podeGerenciar && <Button onClick={abrirPublicacao}><Plus />Novo comunicado</Button>}
      </div>

      {podeGerenciar && (
        <div role="tablist" aria-label="Visão dos comunicados" className="flex gap-6 border-b border-border">
          {([["mural", "Mural de comunicados"], ["gerenciar", "Gerenciar"]] as const).map(([id, rotulo]) => (
            <button
              key={id}
              type="button"
              role="tab"
              aria-selected={aba === id}
              onClick={() => setAba(id)}
              className={cn(
                "-mb-px cursor-pointer border-b-2 pb-3 text-sm font-medium transition-colors",
                aba === id ? "border-primary text-primary" : "border-transparent text-muted-foreground hover:text-foreground",
              )}
            >
              {rotulo}
            </button>
          ))}
        </div>
      )}

      <div className="flex flex-wrap items-end gap-4 border-b border-border pb-6">
        <span className="flex items-center gap-2 pb-2 text-sm text-muted-foreground"><Filter size={16} />Filtros</span>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-de" className="text-xs text-muted-foreground">De</Label>
          <Input id="filtro-de" type="date" className="w-44" value={filtros.de} onChange={(e) => alterarFiltro({ de: e.target.value })} />
        </div>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-ate" className="text-xs text-muted-foreground">Até</Label>
          <Input id="filtro-ate" type="date" className="w-44" value={filtros.ate} onChange={(e) => alterarFiltro({ ate: e.target.value })} />
        </div>
        {podeGerenciar && (
          <div className="space-y-1.5">
            <Label htmlFor="filtro-status" className="text-xs text-muted-foreground">Status</Label>
            <NativeSelect id="filtro-status" className="w-40" value={filtros.status} onChange={(e) => alterarFiltro({ status: e.target.value as StatusComunicado })}>
              <option value="ATIVO">Ativos</option>
              <option value="INATIVO">Inativos</option>
            </NativeSelect>
          </div>
        )}
      </div>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {pagina && comunicados.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhum comunicado encontrado.</p>
      )}

      {destaque && (
        <button
          type="button"
          aria-label={`Comunicado mais recente: ${destaque.titulo}`}
          onClick={() => setParaLer(destaque)}
          className="block w-full cursor-pointer rounded-2xl bg-primary p-6 text-left text-primary-foreground shadow transition-shadow hover:shadow-lg sm:p-8"
        >
          <span className="flex items-start justify-between gap-4">
            <span className="flex flex-wrap items-center gap-3 text-sm">
              <span className="rounded-md bg-primary-foreground/15 px-2.5 py-1 text-xs font-medium uppercase tracking-wide">Mais recente</span>
              <span className="opacity-80">{formatarDataCurta(destaque.dataPublicacao)}</span>
            </span>
            <Megaphone size={18} aria-hidden />
          </span>
          <span className="mt-4 block font-display text-2xl font-semibold sm:text-3xl">{destaque.titulo}</span>
          <span className="mt-3 block max-w-3xl line-clamp-3 whitespace-pre-line text-sm opacity-90">{destaque.conteudo}</span>
          <span className="mt-6 flex items-center justify-between gap-4 text-xs opacity-80">
            <span>Publicado por {destaque.nomeEmissor}</span>
            <ArrowRight size={16} aria-hidden />
          </span>
        </button>
      )}

      {noMural ? (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" aria-label="Lista de comunicados">
          {demais.map((comunicado) => (
            <li key={comunicado.id}>
              <button
                type="button"
                onClick={() => setParaLer(comunicado)}
                className="block h-full w-full cursor-pointer rounded-xl border bg-card p-5 text-left shadow transition-shadow hover:shadow-md"
              >
                <span className="flex items-center gap-2 text-sm text-muted-foreground">
                  <CalendarDays size={14} />{formatarDataCurta(comunicado.dataPublicacao)}
                  {comunicado.status === "INATIVO" && <Badge variant="muted" className="ml-auto">Inativo</Badge>}
                </span>
                <span className="mt-3 block font-semibold">{comunicado.titulo}</span>
                <span className="mt-2 block line-clamp-3 whitespace-pre-line text-sm text-muted-foreground">{comunicado.conteudo}</span>
              </button>
            </li>
          ))}
        </ul>
      ) : (
        <ul className="grid gap-3" aria-label="Lista de comunicados">
          {comunicados.map((comunicado) => (
            <li key={comunicado.id}>
              <Card className={comunicado.status === "INATIVO" ? "opacity-70" : undefined}>
                <CardContent className="space-y-3 p-4 sm:p-5">
                  <div className="flex flex-wrap items-center gap-2">
                    <strong className="text-base">{comunicado.titulo}</strong>
                    <StatusBadge status={comunicado.status} />
                  </div>
                  <p className="line-clamp-2 whitespace-pre-line text-sm">{comunicado.conteudo}</p>
                  <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
                    <span className="flex items-center gap-1.5 text-sm text-muted-foreground"><CalendarDays size={14} />{formatarDataHora(comunicado.dataPublicacao)}</span>
                    <span className="flex items-center gap-1.5 text-sm text-muted-foreground"><User size={14} />{comunicado.nomeEmissor}</span>
                    <div className="ml-auto flex gap-2">
                      <Button variant="outline" size="sm" onClick={() => setParaLer(comunicado)}>Ler completo</Button>
                      {comunicado.status === "ATIVO" && (
                        <Button variant="outline" size="sm" className="text-destructive" onClick={() => { setErroInativacao(""); setParaInativar(comunicado); }}>
                          <Ban />Inativar
                        </Button>
                      )}
                    </div>
                  </div>
                </CardContent>
              </Card>
            </li>
          ))}
        </ul>
      )}

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={Boolean(paraLer)} onOpenChange={(aberto) => { if (!aberto) setParaLer(null); }}>
        <DialogContent className="max-h-[90vh] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
          <DialogTitle>{paraLer?.titulo}</DialogTitle>
          <DialogDescription>
            {paraLer && <>Publicado em {formatarDataHora(paraLer.dataPublicacao)} por {paraLer.nomeEmissor}.</>}
          </DialogDescription>
          <p className="whitespace-pre-line text-sm">{paraLer?.conteudo}</p>
          <DialogFooter><Button variant="outline" onClick={() => setParaLer(null)}>Fechar</Button></DialogFooter>
        </DialogContent>
      </Dialog>

      <Dialog open={publicando} onOpenChange={setPublicando}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <DialogTitle>Novo comunicado</DialogTitle>
          <DialogDescription>O comunicado fica visível para todos os moradores e porteiros assim que for publicado.</DialogDescription>
          <form onSubmit={publicar} className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="titulo-comunicado">Título</Label>
              <Input id="titulo-comunicado" maxLength={MAX_TITULO} value={novo.titulo} onChange={(e) => setNovo({ ...novo, titulo: e.target.value })} />
              <p className="text-right text-xs text-muted-foreground">{novo.titulo.length}/{MAX_TITULO}</p>
            </div>
            <div className="space-y-2">
              <Label htmlFor="conteudo-comunicado">Conteúdo</Label>
              <Textarea id="conteudo-comunicado" rows={6} value={novo.conteudo} onChange={(e) => setNovo({ ...novo, conteudo: e.target.value })} />
            </div>
            {erroPublicacao && <p role="alert" className="text-sm text-destructive">{erroPublicacao}</p>}
            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={() => setPublicando(false)}>Cancelar</Button>
              <Button type="submit" disabled={!podePublicar}>{enviando ? "Publicando…" : "Publicar"}</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(paraInativar)} onOpenChange={(aberto) => { if (!aberto) setParaInativar(null); }}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Inativar comunicado?</DialogTitle>
          <DialogDescription>
            {paraInativar && <>“{paraInativar.titulo}” deixará de aparecer para moradores e porteiros. Esta ação não pode ser desfeita.</>}
          </DialogDescription>
          {erroInativacao && <p role="alert" className="text-sm text-destructive">{erroInativacao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setParaInativar(null)}>Voltar</Button>
            <Button variant="destructive" onClick={confirmarInativacao}><Ban />Confirmar inativação</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
