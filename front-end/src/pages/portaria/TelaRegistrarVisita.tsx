import { useState, type FormEvent } from "react";
import { Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Label } from "@/components/ui/label";
import { BuscaDeUnidade } from "@/components/espacos/BuscaDeUnidade";
import { rotuloUnidade } from "@/lib/unidades";
import { mensagemDeErro } from "@/services/api";
import type { UnidadeHabitacionalDetalhe } from "@/services/espacos/tipos";
import { listarOpcoesDeUnidades } from "@/services/espacos/unidadesService";
import { registrarVisita } from "@/services/portaria/visitasService";

interface Props {
  idVisitante: string;
  aoAbrir: () => void;
  aoRegistrar: (mensagemDeSucesso: string) => void;
}

export function TelaRegistrarVisita({ idVisitante, aoAbrir, aoRegistrar }: Props) {
  const [adicionando, setAdicionando] = useState(false);
  const [unidades, setUnidades] = useState<UnidadeHabitacionalDetalhe[] | null>(null); // null: ainda carregando
  const [erroUnidades, setErroUnidades] = useState("");
  const [unidadeId, setUnidadeId] = useState("");
  const [erroRegistro, setErroRegistro] = useState("");
  const [enviando, setEnviando] = useState(false);

  function abrirFormulario() {
    aoAbrir();
    setUnidadeId("");
    setErroRegistro("");
    setErroUnidades("");
    setUnidades(null);
    setAdicionando(true);
    listarOpcoesDeUnidades({ status: "ATIVO" })
      .then(setUnidades)
      .catch((e) => setErroUnidades(mensagemDeErro(e)));
  }

  async function registrar(evento: FormEvent) {
    evento.preventDefault();
    setErroRegistro("");
    setEnviando(true);
    try {
      const visita = await registrarVisita({ idUnidadeDestino: unidadeId, idVisitante });
      setAdicionando(false);
      aoRegistrar(`Visita registrada na unidade ${rotuloUnidade({ nome: visita.nomeUnidade, bloco: visita.blocoUnidade })}.`);
    } catch (e) {
      setErroRegistro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <>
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
            <BuscaDeUnidade id="unidade-visita" unidades={unidades} valor={unidadeId} aoSelecionar={setUnidadeId} />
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
    </>
  );
}
