import { useEffect, useState, type FormEvent } from "react";
import { CalendarDays, CircleCheck, Home, Plus, TriangleAlert } from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/input";
import { Paginacao } from "@/components/ui/paginacao";
import { formatarCpf } from "@/lib/cpf";
import { formatarDataHora } from "@/lib/datas";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { Pagina } from "@/services/comunicacao/tipos";
import type { UnidadeHabitacionalDetalhe } from "@/services/espacos/tipos";
import { listarUnidades } from "@/services/espacos/unidadesService";
import type { Visitante } from "@/services/portaria/tipos";
import type { Visita } from "@/services/portaria/visitasTipos";
import { listarVisitasDoVisitante, registrarVisita } from "@/services/portaria/visitasService";

const TAMANHO_PAGINA = 5;

const rotuloUnidade = (u: { nome: string; bloco: string }) => `${u.nome} – Bloco ${u.bloco}`;

interface Props {
  /** Visitante cujos detalhes são exibidos; `null` mantém o diálogo fechado. */
  visitante: Visitante | null;
  onFechar: () => void;
}

/**
 * Detalhes de um visitante: histórico paginado das visitas (mais recentes primeiro)
 * e o registro de uma nova visita a uma unidade habitacional ativa.
 */
export function VisitasDoVisitanteDialog({ visitante, onFechar }: Props) {
  return (
    <Dialog open={Boolean(visitante)} onOpenChange={(aberto) => { if (!aberto) onFechar(); }}>
      <DialogContent className="max-h-[90vh] w-[calc(100%-2rem)] overflow-y-auto rounded-lg">
        {/* key: cada visitante abre com estado limpo (página, formulário e avisos) */}
        {visitante && <Conteudo key={visitante.id} visitante={visitante} onFechar={onFechar} />}
      </DialogContent>
    </Dialog>
  );
}

function Conteudo({ visitante, onFechar }: { visitante: Visitante; onFechar: () => void }) {
  const [pagina, setPagina] = useState<Pagina<Visita> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [recarga, setRecarga] = useState(0); // muda a cada visita registrada para refazer a consulta
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [adicionando, setAdicionando] = useState(false);
  const [unidades, setUnidades] = useState<UnidadeHabitacionalDetalhe[] | null>(null); // null: ainda carregando
  const [erroUnidades, setErroUnidades] = useState("");
  const [unidadeId, setUnidadeId] = useState("");
  const [erroRegistro, setErroRegistro] = useState("");
  const [enviando, setEnviando] = useState(false);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas
    listarVisitasDoVisitante(visitante.id, { page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => { if (atual) { setErroLista(""); setPagina(resultado); } })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [visitante.id, numeroPagina, recarga]);

  function abrirFormulario() {
    setSucesso("");
    setUnidadeId("");
    setErroRegistro("");
    setErroUnidades("");
    setUnidades(null);
    setAdicionando(true);
    listarUnidades({ status: "ATIVO" })
      .then(setUnidades)
      .catch((e) => setErroUnidades(mensagem(e)));
  }

  async function registrar(evento: FormEvent) {
    evento.preventDefault();
    setErroRegistro("");
    setEnviando(true);
    try {
      const visita = await registrarVisita({ idUnidadeDestino: unidadeId, idVisitante: visitante.id });
      setAdicionando(false);
      setSucesso(`Visita registrada na unidade ${rotuloUnidade({ nome: visita.nomeUnidade, bloco: visita.blocoUnidade })}.`);
      setNumeroPagina(0); // a mais recente aparece na primeira página
      setRecarga((n) => n + 1);
    } catch (e) {
      setErroRegistro(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  const visitas = pagina?.content ?? [];

  return (
    <>
      <DialogTitle className="[overflow-wrap:anywhere]">Visitas de {visitante.nome}</DialogTitle>
      <DialogDescription>CPF {formatarCpf(visitante.cpf)}</DialogDescription>

      <div className="min-w-0 space-y-4">
        {!adicionando && (
          <div className="flex justify-end">
            <Button size="sm" onClick={abrirFormulario}><Plus />Adicionar visita</Button>
          </div>
        )}

        {adicionando && (
          <form onSubmit={registrar} className="space-y-3 rounded-lg border border-border p-4">
            {erroUnidades && <p role="alert" className="text-sm text-destructive">Não foi possível carregar as unidades: {erroUnidades}</p>}
            {!unidades && !erroUnidades && <p className="text-sm text-muted-foreground">Carregando…</p>}
            {unidades?.length === 0 && <p role="alert" className="text-sm text-destructive">Não há unidades habitacionais ativas cadastradas.</p>}
            {unidades && unidades.length > 0 && (
              <div className="space-y-2">
                <Label htmlFor="unidade-visita">Unidade visitada</Label>
                <NativeSelect id="unidade-visita" value={unidadeId} onChange={(e) => setUnidadeId(e.target.value)}>
                  <option value="">Selecione…</option>
                  {unidades.map((u) => <option key={u.id} value={u.id}>{rotuloUnidade(u)}</option>)}
                </NativeSelect>
                <p className="text-xs text-muted-foreground">A data e a hora da visita são registradas automaticamente.</p>
              </div>
            )}
            {erroRegistro && <p role="alert" className="text-sm text-destructive">{erroRegistro}</p>}
            <div className="flex justify-end gap-2">
              <Button type="button" variant="outline" size="sm" onClick={() => setAdicionando(false)}>Cancelar</Button>
              <Button type="submit" size="sm" disabled={!unidadeId || enviando}>{enviando ? "Registrando…" : "Registrar visita"}</Button>
            </div>
          </form>
        )}

        {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
        {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

        {pagina && visitas.length === 0 && (
          <p className="rounded-xl border border-dashed p-6 text-center text-sm text-muted-foreground">Nenhuma visita registrada para este visitante.</p>
        )}

        <ul className="grid gap-2" aria-label="Visitas do visitante">
          {visitas.map((v) => (
            <li key={v.id} className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-lg border border-border p-3 text-sm">
              <span className="flex items-center gap-1.5 font-medium"><Home size={14} />Unidade {rotuloUnidade({ nome: v.nomeUnidade, bloco: v.blocoUnidade })}</span>
              <span className="flex items-center gap-1.5 text-muted-foreground"><CalendarDays size={14} />{formatarDataHora(v.dataEHoraVisita)}</span>
            </li>
          ))}
        </ul>

        {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}
      </div>

      <DialogFooter><Button variant="outline" onClick={onFechar}>Fechar</Button></DialogFooter>
    </>
  );
}
