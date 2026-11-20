import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Ban, CalendarDays, CalendarPlus, CircleCheck, Clock, Home, TriangleAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardContent } from "@/components/ui/card";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { formatarData, formatarHorario } from "@/lib/datas";
import { cancelarReserva, listarReservas } from "@/services/espacos/reservasService";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { Reserva, Unidade } from "@/services/espacos/tipos";

/** Unidades distintas presentes numa lista de reservas, ordenadas por bloco e nome. */
function unidadesDasReservas(reservas: Reserva[]): Unidade[] {
  const porId = new Map(reservas.map((reserva) => [reserva.idUnidade, { id: reserva.idUnidade, nome: reserva.unidadeNome, bloco: reserva.unidadeBloco }]));
  return [...porId.values()].sort((a, b) => `${a.bloco}${a.nome}`.localeCompare(`${b.bloco}${b.nome}`));
}

function StatusBadge({ status }: { status: Reserva["status"] }) {
  return status === "ATIVA"
    ? <Badge><CircleCheck />Ativa</Badge>
    : <Badge variant="muted"><Ban />Cancelada</Badge>;
}

/** Gerenciar Reservas (listagem e cancelamento). */
export default function GerenciarReservasPage() {
  const { perfilAtivo } = useAuth();
  const ehMorador = perfilAtivo === "MORADOR";

  const [reservas, setReservas] = useState<Reserva[]>([]);
  const [unidades, setUnidades] = useState<Unidade[]>([]);
  const [filtros, setFiltros] = useState({ idUnidade: "", dataInicio: "", dataFim: "" });
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");
  const [paraCancelar, setParaCancelar] = useState<Reserva | null>(null);
  const [erroCancelamento, setErroCancelamento] = useState("");

  const carregar = useCallback(async () => {
    try {
      setErroLista("");
      const lista = await listarReservas(filtros);
      setReservas(lista);
      // A API não tem rota de unidades: as opções do filtro vêm das próprias reservas
      if (!filtros.idUnidade) setUnidades(unidadesDasReservas(lista));
    } catch (e) {
      setReservas([]);
      setErroLista(mensagem(e));
    }
  }, [filtros]);

  useEffect(() => { carregar(); }, [carregar]);

  async function confirmarCancelamento() {
    if (!paraCancelar) return;
    try {
      await cancelarReserva(paraCancelar.idReserva);
      setParaCancelar(null);
      setSucesso("Reserva cancelada. O horário foi liberado para novas reservas.");
      await carregar();
    } catch (e) {
      setErroCancelamento(mensagem(e));
    }
  }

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

      <Card>
        <CardContent className="grid gap-4 pt-6 sm:grid-cols-3">
          <div className="space-y-2">
            <Label htmlFor="filtro-unidade">Unidade</Label>
            <NativeSelect id="filtro-unidade" value={filtros.idUnidade} onChange={(e) => setFiltros({ ...filtros, idUnidade: e.target.value })}>
              <option value="">Todas</option>
              {unidades.map((unidade) => <option key={unidade.id} value={unidade.id}>{unidade.nome} – Bloco {unidade.bloco}</option>)}
            </NativeSelect>
          </div>
          <div className="space-y-2">
            <Label htmlFor="filtro-inicio">De</Label>
            <Input id="filtro-inicio" type="date" value={filtros.dataInicio} onChange={(e) => setFiltros({ ...filtros, dataInicio: e.target.value })} />
          </div>
          <div className="space-y-2">
            <Label htmlFor="filtro-fim">Até</Label>
            <Input id="filtro-fim" type="date" value={filtros.dataFim} onChange={(e) => setFiltros({ ...filtros, dataFim: e.target.value })} />
          </div>
        </CardContent>
      </Card>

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

      <Dialog open={Boolean(paraCancelar)} onOpenChange={(aberto) => { if (!aberto) setParaCancelar(null); }}>
        <DialogContent className="w-[calc(100%-2rem)] rounded-lg">
          <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>
          <DialogTitle>Cancelar reserva?</DialogTitle>
          <DialogDescription>
            {paraCancelar && <>{paraCancelar.espacoNome}, {formatarData(paraCancelar.dataReserva)}, das {formatarHorario(paraCancelar.horarioInicio)} às {formatarHorario(paraCancelar.horarioTermino)}. O horário ficará livre para outros moradores. Esta ação não pode ser desfeita.</>}
          </DialogDescription>
          {erroCancelamento && <p role="alert" className="text-sm text-destructive">{erroCancelamento}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setParaCancelar(null)}>Voltar</Button>
            <Button variant="destructive" onClick={confirmarCancelamento}><Ban />Confirmar cancelamento</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
