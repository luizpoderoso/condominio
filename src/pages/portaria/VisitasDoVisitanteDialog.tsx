import { useEffect, useState } from "react";
import { CalendarDays, CircleCheck, Home, TriangleAlert } from "lucide-react";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { manterDialogoComListaAberta } from "@/components/espacos/BuscaDeUnidade";
import { rotuloUnidade } from "@/lib/unidades";
import { Paginacao } from "@/components/ui/paginacao";
import { mascararCpf } from "@/lib/cpf";
import { formatarDataHora } from "@/lib/datas";
import { mensagemDeErro as mensagem } from "@/services/api";
import type { Pagina } from "@/services/comunicacao/tipos";
import type { Visitante } from "@/services/portaria/tipos";
import type { Visita } from "@/services/portaria/visitasTipos";
import { listarVisitasDoVisitante } from "@/services/portaria/visitasService";
import { TelaRegistrarVisita } from "./TelaRegistrarVisita";

const TAMANHO_PAGINA = 5;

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
      <DialogContent onEscapeKeyDown={manterDialogoComListaAberta}>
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

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas
    listarVisitasDoVisitante(visitante.id, { page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => { if (atual) { setErroLista(""); setPagina(resultado); } })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [visitante.id, numeroPagina, recarga]);

  const visitas = pagina?.content ?? [];

  return (
    <>
      <DialogTitle className="[overflow-wrap:anywhere]">Visitas de {visitante.nome}</DialogTitle>
      <DialogDescription>{mascararCpf(visitante.cpf)}</DialogDescription>

      <div className="min-w-0 space-y-4">
        <TelaRegistrarVisita idVisitante={visitante.id} aoAbrir={() => setSucesso("")} aoRegistrar={(mensagemDeSucesso) => {
          setSucesso(mensagemDeSucesso);
          setNumeroPagina(0); // a mais recente aparece na primeira página
          setRecarga((contador) => contador + 1);
        }} />

        {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
        {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

        {pagina && visitas.length === 0 && (
          <p className="rounded-xl border border-dashed p-6 text-center text-sm text-muted-foreground">Nenhuma visita registrada para este visitante.</p>
        )}

        <ul className="grid gap-2" aria-label="Visitas do visitante">
          {visitas.map((visita) => (
            <li key={visita.id} className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 rounded-lg border border-border p-3 text-sm">
              <span className="flex items-center gap-1.5 font-medium"><Home size={14} />Unidade {rotuloUnidade({ nome: visita.nomeUnidade, bloco: visita.blocoUnidade })}</span>
              <span className="flex items-center gap-1.5 text-muted-foreground"><CalendarDays size={14} />{formatarDataHora(visita.dataEHoraVisita)}</span>
            </li>
          ))}
        </ul>

        {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}
      </div>

      <DialogFooter><Button variant="outline" onClick={onFechar}>Fechar</Button></DialogFooter>
    </>
  );
}
