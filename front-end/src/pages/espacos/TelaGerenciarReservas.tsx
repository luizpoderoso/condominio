import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Ban, CalendarDays, CalendarPlus, CircleCheck, Clock, Home, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { CampoDeFiltro, Filtros } from "@/components/ui/filtros";
import { Paginacao } from "@/components/ui/paginacao";
import { Input, NativeSelect } from "@/components/ui/input";
import { formatarData, formatarHorario } from "@/lib/datas";
import { cancelarReserva, listarMinhasUnidades, listarReservas } from "@/services/espacos/reservasService";
import { listarOpcoesDeUnidades } from "@/services/espacos/unidadesService";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { Reserva, Unidade } from "@/services/espacos/tipos";
import type { Pagina } from "@/services/comunicacao/tipos";

const TAMANHO_PAGINA = 10;


function StatusBadge({ status }: { status: Reserva["status"] }) {
  return status === "ATIVA"
    ? <Badge><CircleCheck />Ativa</Badge>
    : <Badge variant="muted"><Ban />Cancelada</Badge>;
}

/** Gerenciar Reservas (listagem e cancelamento). */
export default function TelaGerenciarReservas() {
  const { perfilAtivo } = useAuth();
  const ehMorador = perfilAtivo === "MORADOR";

  const [pagina, setPagina] = useState<Pagina<Reserva> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0); // muda a cada cancelamento para refazer a consulta
  const [unidades, setUnidades] = useState<Unidade[]>([]);
  const [filtros, setFiltros] = useState({ idUnidade: "", dataInicio: "", dataFim: "" });
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");
  const [paraCancelar, setParaCancelar] = useState<Reserva | null>(null);
  const [erroCancelamento, setErroCancelamento] = useState("");
  const [cancelando, setCancelando] = useState(false);

  // Opções do filtro de unidade: o morador escolhe entre as suas; os demais perfis, entre todas as do condomínio
  useEffect(() => {
    const buscarUnidades = ehMorador ? listarMinhasUnidades() : listarOpcoesDeUnidades();
    buscarUnidades.then(setUnidades).catch(() => setUnidades([]));
  }, [ehMorador]);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas
    setErroLista("");
    listarReservas({ ...filtros, page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => { if (atual) setPagina(resultado); })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [filtros, numeroPagina, recarga]);

  function alterarFiltros(novos: typeof filtros) {
    setFiltros(novos);
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  async function confirmarCancelamento() {
    if (!paraCancelar) return;
    setCancelando(true);
    try {
      await cancelarReserva(paraCancelar.idReserva);
      setParaCancelar(null);
      setSucesso("Reserva cancelada. O horário foi liberado para novas reservas.");
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroCancelamento(mensagem(e));
    } finally {
      setCancelando(false);
    }
  }

  const reservas = pagina?.content ?? [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Espaços</p>
          <h1 className="font-display text-3xl font-semibold">Reservas</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {ehMorador ? "Reservas das suas unidades habitacionais." : "Todas as reservas do condomínio."}
          </p>
        </div>
        {ehMorador && <Button asChild><Link to="/reservas/nova"><CalendarPlus />Nova reserva</Link></Button>}
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-unidade" rotulo="Unidade" className="sm:w-48">
          <NativeSelect id="filtro-unidade" value={filtros.idUnidade} onChange={(e) => alterarFiltros({ ...filtros, idUnidade: e.target.value })}>
            <option value="">Todas</option>
            {unidades.map((unidade) => <option key={unidade.id} value={unidade.id}>{unidade.nome} – Bloco {unidade.bloco}</option>)}
          </NativeSelect>
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-inicio" rotulo="De" className="sm:w-44">
          <Input id="filtro-inicio" type="date" value={filtros.dataInicio} onChange={(e) => alterarFiltros({ ...filtros, dataInicio: e.target.value })} />
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-fim" rotulo="Até" className="sm:w-44">
          <Input id="filtro-fim" type="date" value={filtros.dataFim} onChange={(e) => alterarFiltros({ ...filtros, dataFim: e.target.value })} />
        </CampoDeFiltro>
      </Filtros>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {!erroLista && reservas.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhuma reserva encontrada.</p>
      )}

      <ul className="grid gap-3" aria-label="Lista de reservas">
        {reservas.map((reserva) => (
          <li key={reserva.idReserva}>
            <Card className={reserva.status === "CANCELADA" ? "opacity-70" : undefined}>
              <CardContent className="flex flex-wrap items-center gap-4 p-4 sm:p-5">
                <div className="min-w-0 flex-1 space-y-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <strong className="text-base">{reserva.espacoNome}</strong>
                    <StatusBadge status={reserva.status} />
                  </div>
                  <div className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-muted-foreground">
                    <span className="flex items-center gap-1.5"><CalendarDays size={14} />{formatarData(reserva.dataReserva)}</span>
                    <span className="flex items-center gap-1.5"><Clock size={14} />{formatarHorario(reserva.horarioInicio)} – {formatarHorario(reserva.horarioTermino)}</span>
                    <span className="flex items-center gap-1.5"><Home size={14} />{reserva.unidadeNome} – Bloco {reserva.unidadeBloco}</span>
                  </div>
                </div>
                {reserva.status === "ATIVA" && (
                  <Button variant="outline" size="sm" className="text-destructive" onClick={() => { setErroCancelamento(""); setParaCancelar(reserva); }}>
                    <Ban />Cancelar
                  </Button>
                )}
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      <Dialog open={Boolean(paraCancelar)} onOpenChange={(aberto) => { if (!aberto && !cancelando) setParaCancelar(null); }}>
        <DialogContent>
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Cancelar reserva?</DialogTitle>
          <DialogDescription>
            {paraCancelar && <>{paraCancelar.espacoNome}, {formatarData(paraCancelar.dataReserva)}, das {formatarHorario(paraCancelar.horarioInicio)} às {formatarHorario(paraCancelar.horarioTermino)}. O horário ficará livre para outros moradores. Esta ação não pode ser desfeita.</>}
          </DialogDescription>
          {erroCancelamento && <p role="alert" className="text-sm text-destructive">{erroCancelamento}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setParaCancelar(null)} disabled={cancelando}>Voltar</Button>
            <Button variant="destructive" onClick={confirmarCancelamento} disabled={cancelando}><Ban />Confirmar cancelamento</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
