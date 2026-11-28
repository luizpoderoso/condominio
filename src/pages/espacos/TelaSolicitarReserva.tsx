import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { CalendarCheck, CircleCheck, Clock, ShieldAlert, Users } from "lucide-react";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { dataDeHoje, formatarData, formatarHorario } from "@/lib/datas";
import { cn } from "@/lib/utils";
import {
  buscarTurnosDisponiveis, listarEspacosAtivos, listarMinhasUnidades, solicitarReserva,
} from "@/services/espacos/reservasService";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { EspacoDeLazer, Reserva, Turno, Unidade } from "@/services/espacos/tipos";

const rotuloUnidade = (u: { nome: string; bloco: string }) => `${u.nome} – Bloco ${u.bloco}`;
const rotuloTurno = (t: { horarioInicio: string; horarioTermino: string }) =>
  `${formatarHorario(t.horarioInicio)} – ${formatarHorario(t.horarioTermino)}`;

function AvisoErro({ children, className }: { children: React.ReactNode; className?: string }) {
  return (
    <Alert variant="destructive" className={className}>
      <ShieldAlert className="size-4" />
      <AlertDescription>{children}</AlertDescription>
    </Alert>
  );
}

/** Botão selecionável usado para espaços e turnos. */
function Opcao({ selecionada, onClick, children }: { selecionada: boolean; onClick: () => void; children: React.ReactNode }) {
  return (
    <button
      type="button"
      aria-pressed={selecionada}
      onClick={onClick}
      className={cn(
        "rounded-lg border p-3 text-left text-sm transition-colors cursor-pointer",
        selecionada ? "border-primary bg-accent text-accent-foreground ring-1 ring-primary" : "bg-card hover:border-primary/50",
      )}
    >
      {children}
    </button>
  );
}

/** Solicitar Reserva. */
export default function TelaSolicitarReserva() {
  const navigate = useNavigate();
  const hoje = dataDeHoje();

  const [espacos, setEspacos] = useState<EspacoDeLazer[]>([]);
  const [unidades, setUnidades] = useState<Unidade[] | null>(null);
  const [erroEspacos, setErroEspacos] = useState("");
  const [erroUnidades, setErroUnidades] = useState("");
  const [erroTurnos, setErroTurnos] = useState("");
  const [idEspaco, setIdEspaco] = useState("");
  const [data, setData] = useState("");
  const [turnos, setTurnos] = useState<Turno[] | null>(null);
  const [idTurno, setIdTurno] = useState("");
  const [idUnidade, setIdUnidade] = useState("");
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [comprovante, setComprovante] = useState<Reserva | null>(null);

  // Carregamento de espaços e das unidades do morador
  useEffect(() => {
    listarEspacosAtivos()
      .then((lista) => { setEspacos(lista); setErroEspacos(""); })
      .catch((e) => setErroEspacos(mensagem(e)));
    listarMinhasUnidades()
      .then((lista) => {
        setUnidades(lista);
        setIdUnidade(lista.length === 1 ? lista[0].id : "");
        setErroUnidades("");
      })
      .catch((e) => setErroUnidades(mensagem(e)));
  }, []);

  const podeBuscarTurnos = idEspaco !== "" && data !== "" && data >= hoje;

  // Verificação de turnos disponíveis
  useEffect(() => {
    setIdTurno("");
    setErroTurnos("");
    setTurnos(null); // os turnos da escolha anterior não valem para a nova
    if (!podeBuscarTurnos) return;
    let atual = true; // descarta respostas de consultas antigas
    buscarTurnosDisponiveis(idEspaco, data)
      .then((lista) => {
        if (!atual) return;
        // Turnos de hoje que já começaram não podem ser reservados
        const agora = new Date().toTimeString().slice(0, 5);
        setTurnos(data === hoje ? lista.filter((turno) => formatarHorario(turno.horarioInicio) > agora) : lista);
      })
      .catch((e) => { if (atual) setErroTurnos(mensagem(e)); });
    return () => { atual = false; };
  }, [idEspaco, data, hoje, podeBuscarTurnos]);

  if (unidades && unidades.length === 0) {
    return (
      <Alert variant="destructive">
        <ShieldAlert className="size-4" />
        <AlertTitle>Sem unidade vinculada</AlertTitle>
        <AlertDescription>É necessário possuir vínculo com uma unidade habitacional ativa. Procure a administração.</AlertDescription>
      </Alert>
    );
  }

  async function confirmar() {
    setErro("");
    setEnviando(true);
    try {
      setComprovante(await solicitarReserva(idEspaco, { data, idTurno, idUnidade }));
    } catch (e) {
      setErro(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  function novaReserva() {
    setComprovante(null);
    setIdEspaco("");
    setData("");
    setErro("");
  }

  if (comprovante) {
    return (
      <Card className="mx-auto max-w-lg">
        <CardHeader className="items-center text-center">
          <div className="grid size-12 place-items-center rounded-full bg-success text-success-foreground"><CircleCheck size={26} /></div>
          <CardTitle className="text-xl">Reserva confirmada</CardTitle>
          <CardDescription>Guarde estes dados como comprovante.</CardDescription>
        </CardHeader>
        <CardContent className="space-y-4">
          <dl className="grid grid-cols-2 gap-3 rounded-lg bg-muted p-4 text-sm">
            <dt className="text-muted-foreground">Espaço</dt><dd className="font-medium">{comprovante.espacoNome}</dd>
            <dt className="text-muted-foreground">Data</dt><dd className="font-medium">{formatarData(comprovante.dataReserva)}</dd>
            <dt className="text-muted-foreground">Horário</dt><dd className="font-medium">{rotuloTurno(comprovante)}</dd>
            <dt className="text-muted-foreground">Unidade</dt><dd className="font-medium">{rotuloUnidade({ nome: comprovante.unidadeNome, bloco: comprovante.unidadeBloco })}</dd>
          </dl>
          <div className="flex flex-col gap-2 sm:flex-row sm:justify-end">
            <Button variant="outline" asChild><Link to="/reservas">Ver minhas reservas</Link></Button>
            <Button onClick={novaReserva}>Fazer outra reserva</Button>
          </div>
        </CardContent>
      </Card>
    );
  }

  const podeConfirmar = Boolean(idEspaco && data && idTurno && idUnidade) && !enviando;

  return (
    <div className="space-y-6">
      <div>
        <p className="text-xs font-semibold uppercase tracking-widest text-primary">Espaços</p>
        <h1 className="font-display text-3xl font-semibold">Solicitar reserva</h1>
        <p className="mt-1 text-sm text-muted-foreground">Escolha o espaço, a data e o turno desejados.</p>
      </div>

      <Card>
        <CardHeader><CardTitle>1. Espaço de lazer</CardTitle></CardHeader>
        <CardContent className="grid gap-3 sm:grid-cols-3">
          {erroEspacos && <AvisoErro className="sm:col-span-3">{erroEspacos}</AvisoErro>}
          {!erroEspacos && espacos.length === 0 && (
            <p className="text-sm text-muted-foreground sm:col-span-3">Nenhum espaço de lazer disponível para reserva.</p>
          )}
          {espacos.map((espaco) => (
            <Opcao key={espaco.id} selecionada={idEspaco === espaco.id} onClick={() => setIdEspaco(espaco.id)}>
              <strong className="block">{espaco.nome}</strong>
              <span className="mt-1 flex items-center gap-1 text-xs text-muted-foreground"><Users size={12} />Até {espaco.capacidadeMaxima} pessoas</span>
            </Opcao>
          ))}
        </CardContent>
      </Card>

      <Card>
        <CardHeader><CardTitle>2. Data e turno</CardTitle></CardHeader>
        <CardContent className="space-y-4">
          <div className="max-w-xs space-y-2">
            <Label htmlFor="data-reserva">Data</Label>
            <Input id="data-reserva" type="date" min={hoje} value={data} onChange={(e) => setData(e.target.value)} />
          </div>
          {erroTurnos && <AvisoErro>{erroTurnos}</AvisoErro>}
          {turnos === null && !erroTurnos && (
            <p className="text-sm text-muted-foreground">
              {podeBuscarTurnos ? "Carregando turnos…" : "Selecione um espaço e uma data para ver os turnos."}
            </p>
          )}
          {turnos?.length === 0 && <p className="text-sm text-muted-foreground">Nenhum turno disponível nesta data.</p>}
          {turnos && turnos.length > 0 && (
            <div className="grid grid-cols-2 gap-2 sm:grid-cols-4" role="group" aria-label="Turnos disponíveis">
              {turnos.map((turno) => (
                <Opcao key={turno.id} selecionada={idTurno === turno.id} onClick={() => setIdTurno(turno.id)}>
                  <span className="flex items-center gap-1.5 font-medium"><Clock size={14} />{rotuloTurno(turno)}</span>
                </Opcao>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      <Card>
        <CardHeader><CardTitle>3. Unidade e confirmação</CardTitle></CardHeader>
        <CardContent className="space-y-4">
          {erroUnidades && <AvisoErro>Não foi possível carregar suas unidades: {erroUnidades}</AvisoErro>}
          {unidades && unidades.length > 1 ? (
            <div className="max-w-xs space-y-2">
              <Label htmlFor="unidade">Unidade habitacional</Label>
              <NativeSelect id="unidade" value={idUnidade} onChange={(e) => setIdUnidade(e.target.value)}>
                <option value="">Selecione…</option>
                {unidades.map((unidade) => <option key={unidade.id} value={unidade.id}>{rotuloUnidade(unidade)}</option>)}
              </NativeSelect>
            </div>
          ) : (
            unidades?.[0] && <p className="text-sm">Reserva para a unidade <strong>{rotuloUnidade(unidades[0])}</strong>.</p>
          )}

          {erro && (
            <Alert variant="destructive">
              <ShieldAlert className="size-4" />
              <AlertTitle>Não foi possível reservar</AlertTitle>
              <AlertDescription>{erro}</AlertDescription>
            </Alert>
          )}

          <div className="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button variant="ghost" onClick={() => navigate("/")}>Cancelar</Button>
            <Button onClick={confirmar} disabled={!podeConfirmar}>
              <CalendarCheck />{enviando ? "Enviando…" : "Confirmar reserva"}
            </Button>
          </div>
        </CardContent>
      </Card>
    </div>
  );
}
