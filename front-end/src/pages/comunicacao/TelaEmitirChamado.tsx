import { useState, type FormEvent } from "react";
import { Plus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { Input, NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { mensagemDeErro } from "@/services/api";
import { abrirChamado } from "@/services/comunicacao/chamadosService";
import { listarMinhasUnidades } from "@/services/espacos/reservasService";
import type { Unidade } from "@/services/espacos/tipos";

const MAX_TITULO = 100;

const rotuloUnidade = (u: { nome: string; bloco: string }) => `${u.nome} – Bloco ${u.bloco}`;

export function TelaEmitirChamado({ aoEmitir }: { aoEmitir: (mensagemDeSucesso: string) => void }) {
  const [emitindo, setEmitindo] = useState(false);
  const [unidades, setUnidades] = useState<Unidade[] | null>(null); // null: ainda carregando
  const [erroUnidades, setErroUnidades] = useState("");
  const [novo, setNovo] = useState({ unidadeId: "", titulo: "", descricao: "" });
  const [erroEmissao, setErroEmissao] = useState("");
  const [enviando, setEnviando] = useState(false);

  function abrirEmissao() {
    setNovo({ unidadeId: "", titulo: "", descricao: "" });
    setErroEmissao("");
    setErroUnidades("");
    setUnidades(null);
    setEmitindo(true);
    listarMinhasUnidades()
      .then((lista) => {
        setUnidades(lista);
        if (lista.length === 1) setNovo((atual) => ({ ...atual, unidadeId: lista[0].id }));
      })
      .catch((e) => setErroUnidades(mensagemDeErro(e)));
  }

  async function emitir(evento: FormEvent) {
    evento.preventDefault();
    setErroEmissao("");
    setEnviando(true);
    try {
      const aberto = await abrirChamado({ unidadeId: novo.unidadeId, titulo: novo.titulo.trim(), descricao: novo.descricao.trim() });
      setEmitindo(false);
      aoEmitir(`Chamado “${aberto.titulo}” aberto para ${rotuloUnidade({ nome: aberto.nomeUnidade, bloco: aberto.blocoUnidade })}. A equipe vai acompanhar por aqui.`);
    } catch (e) {
      setErroEmissao(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <>
      <Button onClick={abrirEmissao}><Plus />Novo chamado</Button>

    <Dialog open={emitindo} onOpenChange={setEmitindo}>
      <DialogContent>
        <DialogTitle>Novo chamado</DialogTitle>
        <DialogDescription>Descreva o problema de manutenção para a equipe do condomínio.</DialogDescription>

        {erroUnidades && <p role="alert" className="text-sm text-destructive">Não foi possível carregar suas unidades: {erroUnidades}</p>}
        {!unidades && !erroUnidades && <p className="text-sm text-muted-foreground">Carregando…</p>}
        {unidades?.length === 0 && (
          <p role="alert" className="text-sm text-destructive">
            Sem unidade vinculada: é necessário ter vínculo com uma unidade habitacional ativa para abrir um chamado. Procure a administração.
          </p>
        )}

        {unidades && unidades.length > 0 && (
          <form onSubmit={emitir} className="space-y-4">
            {unidades.length > 1 ? (
              <div className="space-y-2">
                <Label htmlFor="unidade-chamado">Unidade habitacional</Label>
                <NativeSelect id="unidade-chamado" value={novo.unidadeId} onChange={(e) => setNovo({ ...novo, unidadeId: e.target.value })}>
                  <option value="">Selecione…</option>
                  {unidades.map((unidade) => <option key={unidade.id} value={unidade.id}>{rotuloUnidade(unidade)}</option>)}
                </NativeSelect>
              </div>
            ) : (
              <p className="text-sm">Chamado para a unidade <strong>{rotuloUnidade(unidades[0])}</strong>.</p>
            )}
            <div className="space-y-2">
              <Label htmlFor="titulo-chamado">Título do chamado</Label>
              <Input id="titulo-chamado" maxLength={MAX_TITULO} value={novo.titulo} onChange={(e) => setNovo({ ...novo, titulo: e.target.value })} />
              <p className="text-right text-xs text-muted-foreground">{novo.titulo.length}/{MAX_TITULO}</p>
            </div>
            <div className="space-y-2">
              <Label htmlFor="descricao-chamado">Descrição do chamado</Label>
              <Textarea id="descricao-chamado" rows={5} value={novo.descricao} onChange={(e) => setNovo({ ...novo, descricao: e.target.value })} />
            </div>
            {erroEmissao && <p role="alert" className="text-sm text-destructive">{erroEmissao}</p>}
            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={() => setEmitindo(false)}>Cancelar</Button>
              <Button type="submit" disabled={!(novo.unidadeId && novo.titulo.trim() && novo.descricao.trim()) || enviando}>
                {enviando ? "Enviando…" : "Abrir chamado"}
              </Button>
            </DialogFooter>
          </form>
        )}
      </DialogContent>
    </Dialog>
    </>
  );
}
