import { useCallback, useEffect, useRef, useState, type FormEvent } from "react";
import { CalendarDays, CircleCheck, Clock, ExternalLink, Plus, TriangleAlert } from "lucide-react";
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
import { dataDeHoje, formatarDataNumerica, formatarMes, MES_VALIDO, mesAtual, somarDias } from "@/lib/datas";
import { formatarMoeda } from "@/lib/moeda";
import { ErroServico, mensagemDeErro as mensagem } from "@/services/api";
import type { Pagina } from "@/services/comunicacao/tipos";
import { listarMinhasUnidades } from "@/services/espacos/reservasService";
import type { Unidade } from "@/services/espacos/tipos";
import { consultarValorBase, darBaixaCobranca, emitirCobrancas, listarCobrancas, pagarCobranca } from "@/services/financas/cobrancasService";
import type { Cobranca, PagamentoCobranca, StatusCobranca, StatusInadimplencia, ValorBaseCobranca } from "@/services/financas/tipos";

const TAMANHO_PAGINA = 10;
const PRAZO_PADRAO_EM_DIAS = 10;
const INTERVALO_CONSULTA_PAGAMENTO_MS = 5000;

type PreviaValorBase =
  | { estado: "carregando" }
  | { estado: "pronta"; dados: ValorBaseCobranca }
  | { estado: "erro"; mensagem: string };

function StatusBadge({ cobranca }: { cobranca: Cobranca }) {
  if (cobranca.status === "PAGA") return <Badge><CircleCheck />Paga</Badge>;
  const vencida = cobranca.dataVencimento < dataDeHoje();
  return vencida
    ? <Badge variant="warning"><TriangleAlert />Vencida</Badge>
    : <Badge variant="muted"><Clock />Pendente</Badge>;
}

type PagamentoAberto = { cobranca: Cobranca; pagamento: PagamentoCobranca };

/**
 * Manter Cobranças e Pagar Cobrança pelo Gateway.
 * Morador vê as cobranças das suas unidades; Síndico e Administrador veem todas; só o Administrador emite.
 * O valor de cada cobrança é calculado pelo sistema (despesas ativas do mês ÷ unidades ativas e ocupadas).
 */
export default function ManterCobrancasPage() {
  const { perfilAtivo } = useAuth();
  const ehAdministrador = perfilAtivo === "ADMINISTRADOR";
  const ehMorador = perfilAtivo === "MORADOR";

  const [pagina, setPagina] = useState<Pagina<Cobranca> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0);
  const [filtros, setFiltros] = useState({ mes: "", status: "" as StatusCobranca | "", situacao: "" as StatusInadimplencia | "", unidade: "" });
  const [unidades, setUnidades] = useState<Unidade[]>([]);
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [emitindo, setEmitindo] = useState(false);
  const [formulario, setFormulario] = useState({ mes: "", vencimento: "" });
  const [previa, setPrevia] = useState<PreviaValorBase | null>(null);
  const [erroEmissao, setErroEmissao] = useState("");
  const [enviando, setEnviando] = useState(false);

  const [pagando, setPagando] = useState<PagamentoAberto | null>(null);
  const [iniciando, setIniciando] = useState<string | null>(null);
  const [erroPagamento, setErroPagamento] = useState("");

  const [baixando, setBaixando] = useState<Cobranca | null>(null);
  const [dataBaixa, setDataBaixa] = useState("");
  const [erroBaixa, setErroBaixa] = useState("");
  const [enviandoBaixa, setEnviandoBaixa] = useState(false);

  const mesDoFiltroValido = filtros.mes === "" || MES_VALIDO.test(filtros.mes);

  // O morador escolhe entre as unidades dele; sem escolha, vê todas (a API restringe pelo token)
  useEffect(() => {
    if (!ehMorador) return;
    listarMinhasUnidades().then(setUnidades).catch(() => setUnidades([]));
  }, [ehMorador]);

  // Não usa o `let atual` das outras telas: com o polling do pagamento, se a API demorasse mais que o
  // intervalo toda resposta seria descartada. Aqui só cai a de outro filtro/página ou mais antiga que a exibida.
  const consultas = useRef({ ultima: 0, minimaValida: 0 });
  useEffect(() => { consultas.current.minimaValida = consultas.current.ultima + 1; }, [filtros, numeroPagina]);

  const carregar = useCallback(async () => {
    if (filtros.mes !== "" && !MES_VALIDO.test(filtros.mes)) return; // mês incompleto ou inválido: não consulta
    const numero = ++consultas.current.ultima;
    try {
      setErroLista("");
      const resultado = await listarCobrancas({
        mesReferencia: filtros.mes,
        status: filtros.status,
        statusInadimplencia: filtros.situacao,
        idUnidade: filtros.unidade,
        page: numeroPagina,
        size: TAMANHO_PAGINA,
      });
      if (numero < consultas.current.minimaValida) return;
      consultas.current.minimaValida = numero;
      setPagina(resultado);
    } catch (e) {
      if (numero < consultas.current.minimaValida) return;
      consultas.current.minimaValida = numero;
      setPagina(null);
      setErroLista(mensagem(e));
    }
  }, [filtros, numeroPagina]);

  useEffect(() => { carregar(); }, [carregar, recarga]);

  // Com o pagamento aberto, reconsulta a listagem até o gateway confirmar
  useEffect(() => {
    if (!pagando) return;
    const intervalo = setInterval(() => setRecarga((contador) => contador + 1), INTERVALO_CONSULTA_PAGAMENTO_MS);
    return () => clearInterval(intervalo);
  }, [pagando]);

  // Confirmado pelo gateway: a listagem traz a cobrança como paga e o pagamento se encerra
  useEffect(() => {
    if (!pagando || !pagina) return;
    const atual = pagina.content.find((candidata) => candidata.idCobranca === pagando.cobranca.idCobranca);
    if (atual?.status === "PAGA") {
      setPagando(null);
      setSucesso(`Pagamento de ${formatarMoeda(atual.valorBase)} (${formatarMes(atual.mesReferencia)}) confirmado.`);
    }
  }, [pagina, pagando]);

  // Prévia da cota: refeita a cada mês escolhido no formulário de emissão
  useEffect(() => {
    if (!emitindo) return;
    if (!MES_VALIDO.test(formulario.mes)) { setPrevia(null); return; }
    let cancelada = false;
    setPrevia({ estado: "carregando" });
    consultarValorBase(formulario.mes)
      .then((dados) => { if (!cancelada) setPrevia({ estado: "pronta", dados }); })
      .catch((e) => { if (!cancelada) setPrevia({ estado: "erro", mensagem: mensagem(e) }); });
    return () => { cancelada = true; };
  }, [emitindo, formulario.mes]);

  function alterarFiltro(alteracao: Partial<typeof filtros>) {
    setFiltros({ ...filtros, ...alteracao });
    setNumeroPagina(0);
  }

  async function pagar(cobranca: Cobranca) {
    setErroPagamento("");
    setSucesso("");
    setIniciando(cobranca.idCobranca);
    try {
      setPagando({ cobranca, pagamento: await pagarCobranca(cobranca.idCobranca) });
    } catch (e) {
      setErroPagamento(mensagem(e));
      // Já paga ou fora do alcance do morador: a listagem está desatualizada
      if (e instanceof ErroServico && (e.status === 409 || e.status === 404)) setRecarga((contador) => contador + 1);
    } finally {
      setIniciando(null);
    }
  }

  // A baixa vale de hoje para trás, mas nunca antes do mês a que a cobrança se refere
  const hoje = dataDeHoje();
  const primeiroDiaDoMes = baixando ? `${baixando.mesReferencia}-01` : "";
  const podeConfirmarBaixa = baixando !== null && !enviandoBaixa
    && /^\d{4}-\d{2}-\d{2}$/.test(dataBaixa) && dataBaixa >= primeiroDiaDoMes && dataBaixa <= hoje;

  function abrirBaixa(cobranca: Cobranca) {
    setSucesso("");
    setErroBaixa("");
    setDataBaixa(dataDeHoje());
    setBaixando(cobranca);
  }

  async function darBaixa(evento: FormEvent) {
    evento.preventDefault();
    if (!baixando || !podeConfirmarBaixa) return;
    setErroBaixa("");
    setEnviandoBaixa(true);
    try {
      await darBaixaCobranca(baixando.idCobranca, dataBaixa);
      setSucesso(`Baixa registrada: ${formatarMoeda(baixando.valorBase)} (${formatarMes(baixando.mesReferencia)}) · Unidade ${baixando.unidadeNome}.`);
      setBaixando(null);
      setRecarga((n) => n + 1);
    } catch (e) {
      setErroBaixa(mensagem(e));
      // Já paga por outro meio (por exemplo, pelo gateway) ou removida: a listagem está desatualizada
      if (e instanceof ErroServico && (e.status === 409 || e.status === 404)) setRecarga((n) => n + 1);
    } finally {
      setEnviandoBaixa(false);
    }
  }

  function abrirEmissao() {
    setFormulario({ mes: mesAtual(), vencimento: somarDias(dataDeHoje(), PRAZO_PADRAO_EM_DIAS) });
    setPrevia(null);
    setErroEmissao("");
    setEmitindo(true);
  }

  async function emitir(evento: FormEvent) {
    evento.preventDefault();
    setErroEmissao("");
    setEnviando(true);
    try {
      const emitidas = await emitirCobrancas({ mesReferencia: formulario.mes, dataVencimento: formulario.vencimento });
      setSucesso(`${emitidas.length} ${emitidas.length === 1 ? "cobrança emitida" : "cobranças emitidas"} para ${formatarMes(formulario.mes)}.`);
      setEmitindo(false);
      setFiltros({ mes: "", status: "", situacao: "", unidade: "" }); // para as novas cobranças não ficarem escondidas
      setNumeroPagina(0);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroEmissao(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  const podeEmitir = previa?.estado === "pronta" && formulario.vencimento !== "" && formulario.vencimento >= dataDeHoje() && !enviando;
  const cobrancas = pagina?.content ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Finanças</p>
          <h1 className="font-display text-3xl font-semibold">Cobranças</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {ehMorador ? "Cobranças das suas unidades habitacionais." : "Cobranças emitidas para as unidades do condomínio."}
          </p>
        </div>
        {ehAdministrador && <Button onClick={abrirEmissao}><Plus />Emitir cobranças</Button>}
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-mes" rotulo="Mês" className="sm:w-44">
          <Input id="filtro-mes" type="month" min="2000-01" max="2099-12" value={filtros.mes} onChange={(e) => alterarFiltro({ mes: e.target.value })} />
          {!mesDoFiltroValido && <p className="text-xs text-destructive">Informe um mês e um ano válidos (4 dígitos).</p>}
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-status" rotulo="Status" className="sm:w-40">
          <NativeSelect id="filtro-status" value={filtros.status} onChange={(e) => alterarFiltro({ status: e.target.value as StatusCobranca | "" })}>
            <option value="">Todas</option>
            <option value="PENDENTE">Pendentes</option>
            <option value="PAGA">Pagas</option>
          </NativeSelect>
        </CampoDeFiltro>
        {ehMorador && unidades.length > 1 && (
          <CampoDeFiltro id="filtro-unidade" rotulo="Unidade" className="sm:w-48">
            <NativeSelect id="filtro-unidade" value={filtros.unidade} onChange={(e) => alterarFiltro({ unidade: e.target.value })}>
              <option value="">Todas as minhas</option>
              {unidades.map((unidade) => <option key={unidade.id} value={unidade.id}>{unidade.nome}{unidade.bloco ? ` · Bloco ${unidade.bloco}` : ""}</option>)}
            </NativeSelect>
          </CampoDeFiltro>
        )}
        {!ehMorador && (
          <CampoDeFiltro id="filtro-situacao" rotulo="Situação da unidade" className="sm:w-48">
            <NativeSelect id="filtro-situacao" value={filtros.situacao} onChange={(e) => alterarFiltro({ situacao: e.target.value as StatusInadimplencia | "" })}>
              <option value="">Todas</option>
              <option value="ADIMPLENTE">Adimplentes</option>
              <option value="INADIMPLENTE">Inadimplentes</option>
            </NativeSelect>
          </CampoDeFiltro>
        )}
      </Filtros>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroPagamento && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroPagamento}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {pagina && cobrancas.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhuma cobrança encontrada.</p>
      )}

      <ul className="grid gap-3" aria-label="Lista de cobranças">
        {cobrancas.map((cobranca) => (
          <li key={cobranca.idCobranca}>
            <Card>
              <CardContent className="space-y-3 p-4 sm:p-5">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <strong className="text-lg">{formatarMoeda(cobranca.valorBase)}</strong>
                    <p className="text-sm text-muted-foreground">Unidade {cobranca.unidadeNome}{cobranca.unidadeBloco ? ` · Bloco ${cobranca.unidadeBloco}` : ""}</p>
                  </div>
                  <StatusBadge cobranca={cobranca} />
                </div>
                <div className="flex flex-wrap items-center gap-x-5 gap-y-1 text-sm text-muted-foreground">
                  <span className="flex items-center gap-1.5 capitalize"><CalendarDays size={14} />{formatarMes(cobranca.mesReferencia)}</span>
                  <span>Vencimento: {formatarDataNumerica(cobranca.dataVencimento)}</span>
                  {cobranca.dataPagamento && <span>Paga em {formatarDataNumerica(cobranca.dataPagamento)}</span>}
                </div>
                {ehAdministrador && cobranca.status === "PENDENTE" && (
                  <div className="flex justify-end">
                    <Button size="sm" variant="outline" onClick={() => abrirBaixa(cobranca)}>Dar baixa</Button>
                  </div>
                )}
                {ehMorador && cobranca.status === "PENDENTE" && (
                  <div className="flex justify-end">
                    <Button size="sm" disabled={iniciando !== null} onClick={() => pagar(cobranca)}>
                      {iniciando === cobranca.idCobranca ? "Abrindo…" : "Pagar"}
                    </Button>
                  </div>
                )}
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={pagando !== null} onOpenChange={(aberto) => { if (!aberto) setPagando(null); }}>
        <DialogContent>
          <DialogTitle>Pagar cobrança</DialogTitle>
          {pagando && (
            <div className="space-y-4">
              <DialogDescription>
                {formatarMoeda(pagando.pagamento.valor)} · {formatarMes(pagando.cobranca.mesReferencia)} · Unidade {pagando.cobranca.unidadeNome}
              </DialogDescription>

              <Button asChild>
                <a href={pagando.pagamento.linkPagamento} target="_blank" rel="noopener noreferrer"><ExternalLink />Ir para o pagamento</a>
              </Button>

              {pagando.pagamento.expiraEm && (
                <p className="text-sm text-muted-foreground">
                  Válido até {new Date(pagando.pagamento.expiraEm).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" })}. Passado o prazo, abra o pagamento de novo para receber um novo link.
                </p>
              )}

              <p className="rounded-lg bg-muted p-3 text-sm">
                A cobrança só passa a Paga quando o banco confirmar o pagamento. Esta tela se atualiza sozinha.
              </p>

              <DialogFooter className="gap-2">
                <Button type="button" variant="outline" onClick={() => setRecarga((contador) => contador + 1)}>Atualizar situação</Button>
                <Button type="button" onClick={() => setPagando(null)}>Fechar</Button>
              </DialogFooter>
            </div>
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={baixando !== null} onOpenChange={(aberto) => { if (!aberto && !enviandoBaixa) setBaixando(null); }}>
        <DialogContent>
          <DialogTitle>Dar baixa na cobrança</DialogTitle>
          {baixando && (
            <form onSubmit={darBaixa} className="space-y-4">
              <DialogDescription>
                {formatarMoeda(baixando.valorBase)} · {formatarMes(baixando.mesReferencia)} · Unidade {baixando.unidadeNome}. Use quando o pagamento foi recebido fora do sistema.
              </DialogDescription>
              <div className="space-y-2">
                <Label htmlFor="data-baixa">Data do pagamento</Label>
                <Input id="data-baixa" type="date" min={primeiroDiaDoMes} max={hoje} value={dataBaixa} onChange={(e) => setDataBaixa(e.target.value)} />
                <p className="text-xs text-muted-foreground">De {formatarDataNumerica(primeiroDiaDoMes)} até hoje.</p>
              </div>
              {erroBaixa && <p role="alert" className="text-sm text-destructive">{erroBaixa}</p>}
              <DialogFooter className="gap-2">
                <Button type="button" variant="outline" onClick={() => setBaixando(null)} disabled={enviandoBaixa}>Cancelar</Button>
                <Button type="submit" disabled={!podeConfirmarBaixa}>{enviandoBaixa ? "Registrando…" : "Confirmar baixa"}</Button>
              </DialogFooter>
            </form>
          )}
        </DialogContent>
      </Dialog>

      <Dialog open={emitindo} onOpenChange={(aberto) => { if (!aberto) setEmitindo(false); }}>
        <DialogContent>
          <DialogTitle>Emitir cobranças</DialogTitle>
          <DialogDescription>Uma cobrança por unidade ativa e ocupada, com o mesmo valor, calculado pelo sistema.</DialogDescription>
          <form onSubmit={emitir} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              <div className="space-y-2">
                <Label htmlFor="mes-cobranca">Mês de referência</Label>
                <Input id="mes-cobranca" type="month" min="2000-01" max="2099-12" value={formulario.mes} onChange={(e) => setFormulario({ ...formulario, mes: e.target.value })} />
              </div>
              <div className="space-y-2">
                <Label htmlFor="vencimento-cobranca">Data de vencimento</Label>
                <Input id="vencimento-cobranca" type="date" min={dataDeHoje()} value={formulario.vencimento} onChange={(e) => setFormulario({ ...formulario, vencimento: e.target.value })} />
              </div>
            </div>

            {previa?.estado === "carregando" && <p className="text-sm text-muted-foreground">Calculando o valor…</p>}
            {previa?.estado === "erro" && <p role="alert" className="text-sm text-destructive">{previa.mensagem}</p>}
            {previa?.estado === "pronta" && (
              <dl className="space-y-1 rounded-lg bg-muted p-4 text-sm" aria-label="Cálculo da cobrança">
                <div className="flex justify-between gap-4"><dt>Despesas ativas do mês</dt><dd>{formatarMoeda(previa.dados.totalDespesas)}</dd></div>
                <div className="flex justify-between gap-4"><dt>Unidades ativas e ocupadas</dt><dd>{previa.dados.quantidadeUnidades}</dd></div>
                <div className="flex justify-between gap-4 font-semibold"><dt>Valor por unidade</dt><dd>{formatarMoeda(previa.dados.valorBase)}</dd></div>
              </dl>
            )}

            {erroEmissao && <p role="alert" className="text-sm text-destructive">{erroEmissao}</p>}
            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={() => setEmitindo(false)}>Cancelar</Button>
              <Button type="submit" disabled={!podeEmitir}>{enviando ? "Emitindo…" : "Emitir cobranças"}</Button>
            </DialogFooter>
          </form>
        </DialogContent>
      </Dialog>
    </div>
  );
}
