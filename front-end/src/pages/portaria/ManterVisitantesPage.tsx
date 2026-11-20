import { useEffect, useState, type FormEvent } from "react";
import { Ban, CircleCheck, Eye, Filter, Plus, Search, TriangleAlert, User } from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Paginacao } from "@/components/ui/paginacao";
import { formatarCpf, somenteDigitos } from "@/lib/cpf";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { Pagina } from "@/services/comunicacao/tipos";
import type { Visitante } from "@/services/portaria/tipos";
import { inativarVisitante, listarVisitantes, registrarVisitante } from "@/services/portaria/visitantesService";
import { VisitasDoVisitanteDialog } from "./VisitasDoVisitanteDialog";

const TAMANHO_PAGINA = 12;
/** Tamanhos do cadastro: nome VARCHAR(120) e CPF CHAR(11) (só dígitos). */
const MAX_NOME = 120;
const TAMANHO_CPF = 11;

/**
 * Manter Visitantes (listagem, registro e inativação).
 * Porteiro e Administrador consultam os visitantes ativos, registram novos e inativam.
 * A inativação anonimiza nome e CPF e não pode ser desfeita.
 */
export default function ManterVisitantesPage() {
  const [pagina, setPagina] = useState<Pagina<Visitante> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [busca, setBusca] = useState("");
  const [recarga, setRecarga] = useState(0); // muda a cada registro/inativação para refazer a consulta
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [registrando, setRegistrando] = useState(false);
  const [novo, setNovo] = useState({ nome: "", cpf: "" });
  const [erroRegistro, setErroRegistro] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [paraDetalhar, setParaDetalhar] = useState<Visitante | null>(null);

  const [paraInativar, setParaInativar] = useState<Visitante | null>(null);
  const [erroInativacao, setErroInativacao] = useState("");
  const [inativando, setInativando] = useState(false);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas enquanto o usuário digita
    listarVisitantes({ nome: busca.trim(), page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => {
        if (!atual) return;
        // Inativou o último item da última página: volta para a nova última página
        if (resultado.content.length === 0 && numeroPagina > 0) {
          setNumeroPagina(Math.max(resultado.totalPages - 1, 0));
          return;
        }
        setErroLista("");
        setPagina(resultado);
      })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [busca, numeroPagina, recarga]);

  function alterarBusca(texto: string) {
    setBusca(texto);
    setNumeroPagina(0); // outra busca, outra lista: volta para a primeira página
  }

  function abrirRegistro() {
    setNovo({ nome: "", cpf: "" });
    setErroRegistro("");
    setRegistrando(true);
  }

  async function registrar(evento: FormEvent) {
    evento.preventDefault();
    setErroRegistro("");
    setEnviando(true);
    try {
      const visitante = await registrarVisitante({ nome: novo.nome.trim(), cpf: novo.cpf });
      setRegistrando(false);
      setSucesso(`Visitante ${visitante.nome} registrado.`);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroRegistro(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  function abrirInativacao(visitante: Visitante) {
    setErroInativacao("");
    setParaInativar(visitante);
  }

  async function confirmarInativacao() {
    if (!paraInativar) return;
    setInativando(true);
    try {
      await inativarVisitante(paraInativar.id);
      setSucesso(`Visitante ${paraInativar.nome} inativado. Nome e CPF foram anonimizados.`);
      setParaInativar(null);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroInativacao(mensagem(e));
    } finally {
      setInativando(false);
    }
  }

  const podeRegistrar = novo.nome.trim() !== "" && novo.cpf.length === TAMANHO_CPF && !enviando;
  const visitantes = pagina?.content ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Portaria</p>
          <h1 className="font-display text-3xl font-semibold">Visitantes</h1>
          <p className="mt-1 text-sm text-muted-foreground">Registre e consulte os visitantes do condomínio.</p>
        </div>
        <Button onClick={abrirRegistro}><Plus />Novo visitante</Button>
      </div>

      <div className="flex flex-wrap items-end gap-4 border-b border-border pb-6">
        <span className="flex items-center gap-2 pb-2 text-sm text-muted-foreground"><Filter size={16} />Filtros</span>
        <div className="space-y-1.5">
          <Label htmlFor="filtro-nome" className="text-xs text-muted-foreground">Nome do visitante</Label>
          <div className="relative">
            <Search size={14} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <Input id="filtro-nome" className="w-64 pl-8" placeholder="Ex.: Carlos" value={busca}
              onChange={(e) => alterarBusca(e.target.value)} />
          </div>
        </div>
      </div>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {pagina && visitantes.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhum visitante encontrado.</p>
      )}

      <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3" aria-label="Lista de visitantes">
        {visitantes.map((visitante) => (
          <li key={visitante.id}>
            <Card className="h-full">
              <CardContent className="flex h-full flex-col gap-3 p-4 sm:p-5">
                <div className="flex items-start gap-3">
                  <div className="grid size-10 shrink-0 place-items-center rounded-lg bg-accent text-accent-foreground"><User size={18} /></div>
                  <div className="min-w-0">
                    <strong className="block break-words text-base">{visitante.nome}</strong>
                    <span className="text-sm text-muted-foreground">CPF {formatarCpf(visitante.cpf)}</span>
                  </div>
                </div>
                <div className="flex flex-wrap gap-2">
                  <Badge><CircleCheck />Ativo</Badge>
                </div>
                <div className="mt-auto flex flex-wrap justify-end gap-2 pt-1">
                  <Button variant="outline" size="sm" onClick={() => setParaDetalhar(visitante)} aria-label={`Detalhes do visitante ${visitante.nome}`}>
                    <Eye />Detalhes
                  </Button>
                  <Button variant="outline" size="sm" className="text-destructive" onClick={() => abrirInativacao(visitante)}
                    aria-label={`Inativar visitante ${visitante.nome}`}>
                    <Ban />Inativar
                  </Button>
                </div>
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={registrando} onOpenChange={setRegistrando}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <DialogTitle>Novo visitante</DialogTitle>
          <DialogDescription>O visitante é registrado como ativo. Não é possível registrar dois visitantes com o mesmo CPF.</DialogDescription>
          <form onSubmit={registrar} className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="nome-visitante">Nome</Label>
              <Input id="nome-visitante" placeholder="Ex.: Carlos Andrade" maxLength={MAX_NOME} value={novo.nome}
                onChange={(e) => setNovo({ ...novo, nome: e.target.value })} />
              <p className="text-right text-xs text-muted-foreground">{novo.nome.length}/{MAX_NOME}</p>
            </div>
            <div className="space-y-2">
              <Label htmlFor="cpf-visitante">CPF</Label>
              <Input id="cpf-visitante" inputMode="numeric" autoComplete="off" placeholder="000.000.000-00" value={formatarCpf(novo.cpf)}
                onChange={(e) => setNovo({ ...novo, cpf: somenteDigitos(e.target.value).slice(0, TAMANHO_CPF) })} />
              <p className="text-right text-xs text-muted-foreground">{novo.cpf.length}/{TAMANHO_CPF}</p>
            </div>
            {erroRegistro && <p role="alert" className="text-sm text-destructive">{erroRegistro}</p>}
            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={() => setRegistrando(false)}>Cancelar</Button>
              <Button type="submit" disabled={!podeRegistrar}>{enviando ? "Registrando…" : "Registrar"}</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <VisitasDoVisitanteDialog visitante={paraDetalhar} onFechar={() => setParaDetalhar(null)} />

      <Dialog open={Boolean(paraInativar)} onOpenChange={(aberto) => { if (!aberto) setParaInativar(null); }}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Inativar visitante?</DialogTitle>
          <DialogDescription>
            {paraInativar && <>O nome e o CPF de {paraInativar.nome} serão anonimizados e ele deixará de aparecer na lista. Esta ação não pode ser desfeita.</>}
          </DialogDescription>
          {erroInativacao && <p role="alert" className="text-sm text-destructive">{erroInativacao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setParaInativar(null)}>Voltar</Button>
            <Button variant="destructive" disabled={inativando} onClick={confirmarInativacao}><Ban />Confirmar inativação</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
