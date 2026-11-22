import { useEffect, useState, type FormEvent } from "react";
import { Ban, CalendarDays, CircleCheck, Pencil, Plus, TriangleAlert } from "lucide-react";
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
import { Textarea } from "@/components/ui/textarea";
import { ANO_MAXIMO, ANO_MINIMO, MES_MAXIMO, MES_MINIMO, formatarMes, mesAtual, mesValido } from "@/lib/datas";
import { formatarMoeda } from "@/lib/moeda";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { Pagina } from "@/services/comunicacao/tipos";
import { atualizarDespesa, inativarDespesa, listarDespesas, registrarDespesa } from "@/services/financas/despesasService";
import type { Despesa, StatusDespesa } from "@/services/financas/tipos";

const TAMANHO_PAGINA = 10;
const MAX_DETALHES = 255;

function StatusBadge({ status }: { status: StatusDespesa }) {
  return status === "ATIVA"
    ? <Badge><CircleCheck />Ativa</Badge>
    : <Badge variant="muted"><Ban />Inativa</Badge>;
}

/**
 * Manter Despesas.
 * Síndico e Administrador consultam a listagem; só o Administrador registra, atualiza e inativa.
 * Despesa inativa não pode mais ser alterada nem inativada de novo.
 */
export default function ManterDespesasPage() {
  const { perfilAtivo } = useAuth();
  const ehAdministrador = perfilAtivo === "ADMINISTRADOR";

  const [pagina, setPagina] = useState<Pagina<Despesa> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0); // muda a cada registro/alteração para refazer a consulta
  const [filtros, setFiltros] = useState({ status: "" as StatusDespesa | "", mes: "" });
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  // edicao: null = formulário fechado; { id: null } = nova despesa; { id } = atualizando aquela despesa
  const [edicao, setEdicao] = useState<{ id: string | null } | null>(null);
  const [formulario, setFormulario] = useState({ detalhes: "", valor: "", mes: "" });
  const [erroFormulario, setErroFormulario] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [paraInativar, setParaInativar] = useState<Despesa | null>(null);
  const [erroInativacao, setErroInativacao] = useState("");
  const [enviandoInativacao, setEnviandoInativacao] = useState(false);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas
    setErroLista("");
    listarDespesas({ status: filtros.status, mes: mesValido(filtros.mes) ? filtros.mes : "", page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => { if (atual) setPagina(resultado); })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [filtros, numeroPagina, recarga]);

  function alterarFiltro(alteracao: Partial<typeof filtros>) {
    setFiltros({ ...filtros, ...alteracao });
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  function abrirRegistro() {
    setFormulario({ detalhes: "", valor: "", mes: mesAtual() });
    setErroFormulario("");
    setEdicao({ id: null });
  }

  function abrirAtualizacao(d: Despesa) {
    setFormulario({ detalhes: d.detalhes, valor: String(d.valor), mes: d.mesReferencia });
    setErroFormulario("");
    setEdicao({ id: d.id });
  }

  async function salvar(evento: FormEvent) {
    evento.preventDefault();
    if (!edicao) return;
    setErroFormulario("");
    setEnviando(true);
    const dados = { detalhes: formulario.detalhes.trim(), valor: Number(formulario.valor), mesReferencia: formulario.mes };
    try {
      if (edicao.id) {
        await atualizarDespesa(edicao.id, dados);
        setSucesso("Despesa atualizada.");
      } else {
        await registrarDespesa(dados);
        setSucesso("Despesa registrada.");
        // Limpa os filtros para a nova despesa não ficar escondida por eles
        setFiltros({ status: "", mes: "" });
        setNumeroPagina(0);
      }
      setEdicao(null);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroFormulario(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  async function confirmarInativacao() {
    if (!paraInativar) return;
    setEnviandoInativacao(true);
    try {
      await inativarDespesa(paraInativar.id);
      setParaInativar(null);
      setSucesso("Despesa inativada. Ela deixa de entrar no cálculo da cota.");
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroInativacao(mensagem(e));
    } finally {
      setEnviandoInativacao(false);
    }
  }

  const podeSalvar = formulario.detalhes.trim() !== "" && Number(formulario.valor) > 0 && mesValido(formulario.mes) && !enviando;
  const despesas = pagina?.content ?? [];
  const filtroMesInvalido = filtros.mes !== "" && !mesValido(filtros.mes);
  const formularioMesInvalido = formulario.mes !== "" && !mesValido(formulario.mes);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Finanças</p>
          <h1 className="font-display text-3xl font-semibold">Despesas</h1>
          <p className="mt-1 text-sm text-muted-foreground">Despesas do condomínio, por mês de referência.</p>
        </div>
        {ehAdministrador && <Button onClick={abrirRegistro}><Plus />Nova despesa</Button>}
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-mes" rotulo="Mês" className="sm:w-44">
          <Input id="filtro-mes" type="month" min={MES_MINIMO} max={MES_MAXIMO} aria-invalid={filtroMesInvalido} value={filtros.mes} onChange={(e) => alterarFiltro({ mes: e.target.value })} />
          {filtroMesInvalido && <p role="alert" className="text-xs text-destructive">Informe um ano entre {ANO_MINIMO} e {ANO_MAXIMO}.</p>}
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-status" rotulo="Status" className="sm:w-40">
          <NativeSelect id="filtro-status" value={filtros.status} onChange={(e) => alterarFiltro({ status: e.target.value as StatusDespesa | "" })}>
            <option value="">Todas</option>
            <option value="ATIVA">Ativas</option>
            <option value="INATIVA">Inativas</option>
          </NativeSelect>
        </CampoDeFiltro>
      </Filtros>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {pagina && despesas.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhuma despesa encontrada.</p>
      )}

      <ul className="grid gap-3" aria-label="Lista de despesas">
        {despesas.map((despesa) => (
          <li key={despesa.id}>
            <Card className={despesa.status === "INATIVA" ? "opacity-70" : undefined}>
              <CardContent className="space-y-3 p-4 sm:p-5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <strong className="text-lg">{formatarMoeda(despesa.valor)}</strong>
                  <StatusBadge status={despesa.status} />
                </div>
                <p className="whitespace-pre-line text-sm">{despesa.detalhes}</p>
                <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
                  <span className="flex items-center gap-1.5 text-sm capitalize text-muted-foreground"><CalendarDays size={14} />{formatarMes(despesa.mesReferencia)}</span>
                  {ehAdministrador && despesa.status === "ATIVA" && (
                    <div className="ml-auto flex gap-2">
                      <Button variant="outline" size="sm" onClick={() => abrirAtualizacao(despesa)}><Pencil />Editar</Button>
                      <Button variant="outline" size="sm" className="text-destructive" onClick={() => { setErroInativacao(""); setParaInativar(despesa); }}>
                        <Ban />Inativar
                      </Button>
                    </div>
                  )}
                </div>
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={edicao !== null} onOpenChange={(aberto) => { if (!aberto && !enviando) setEdicao(null); }}>
        <DialogContent>
          <DialogTitle>{edicao?.id ? "Editar despesa" : "Nova despesa"}</DialogTitle>
          <DialogDescription>Despesas ativas do mês de referência entram no cálculo da cota condominial.</DialogDescription>
          <form onSubmit={salvar} className="space-y-4">
            <div className="space-y-2">
              <Label htmlFor="detalhes-despesa">Detalhes da despesa</Label>
              <Textarea id="detalhes-despesa" rows={3} placeholder="Ex.: Conta de energia das áreas comuns" maxLength={MAX_DETALHES} value={formulario.detalhes} onChange={(e) => setFormulario({ ...formulario, detalhes: e.target.value })} />
              <p className="text-right text-xs text-muted-foreground">{formulario.detalhes.length}/{MAX_DETALHES}</p>
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="valor-despesa">Valor (R$)</Label>
                <Input id="valor-despesa" type="number" placeholder="0,00" inputMode="decimal" min="0.01" step="0.01" value={formulario.valor} onChange={(e) => setFormulario({ ...formulario, valor: e.target.value })} />
              </div>
              <div className="space-y-2">
                <Label htmlFor="mes-despesa">Mês de referência</Label>
                <Input id="mes-despesa" type="month" min={MES_MINIMO} max={MES_MAXIMO} aria-invalid={formularioMesInvalido} value={formulario.mes} onChange={(e) => setFormulario({ ...formulario, mes: e.target.value })} />
                {formularioMesInvalido && <p role="alert" className="text-xs text-destructive">Informe um ano entre {ANO_MINIMO} e {ANO_MAXIMO}.</p>}
              </div>
            </div>
            {erroFormulario && <p role="alert" className="text-sm text-destructive">{erroFormulario}</p>}
            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={() => setEdicao(null)} disabled={enviando}>Cancelar</Button>
              <Button type="submit" disabled={!podeSalvar}>
                {enviando ? "Salvando…" : edicao?.id ? "Salvar alterações" : "Registrar despesa"}
              </Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>

      <Dialog open={Boolean(paraInativar)} onOpenChange={(aberto) => { if (!aberto && !enviandoInativacao) setParaInativar(null); }}>
        <DialogContent>
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Inativar despesa?</DialogTitle>
          <DialogDescription>
            {paraInativar && <>A despesa de {formatarMoeda(paraInativar.valor)} deixará de entrar no cálculo da cota. Esta ação não pode ser desfeita.</>}
          </DialogDescription>
          {erroInativacao && <p role="alert" className="text-sm text-destructive">{erroInativacao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setParaInativar(null)} disabled={enviandoInativacao}>Voltar</Button>
            <Button variant="destructive" onClick={confirmarInativacao} disabled={enviandoInativacao}><Ban />Confirmar inativação</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
