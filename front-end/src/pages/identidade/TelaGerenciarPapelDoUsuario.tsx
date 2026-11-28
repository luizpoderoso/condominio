import { useState, type FormEvent } from "react";
import { Plus, X } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { NativeSelect } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { mensagemDeErro } from "@/services/api";
import { adicionarPapel, PAPEIS_GERENCIAVEIS, removerPapel } from "@/services/identidade/papeisService";
import { buscarUsuario } from "@/services/identidade/usuariosService";
import { ROTULO_PERFIL, type PapelUsuario, type Perfil, type Usuario } from "@/services/identidade/tipos";

interface Props {
  usuario: Usuario;
  aoAtualizar: (usuario: Usuario) => void;
  aoMudarEnvio: (emAndamento: boolean) => void;
}

/** Cada perfil adiciona e remove só os papéis da sua alçada (PAPEIS_GERENCIAVEIS); papéis de usuários inativos não podem ser alterados. */
export function TelaGerenciarPapelDoUsuario({ usuario, aoAtualizar, aoMudarEnvio }: Props) {
  const { perfilAtivo } = useAuth();
  const [novoPapel, setNovoPapel] = useState<Perfil | "">("");
  const [removendoPapel, setRemovendoPapel] = useState<PapelUsuario | null>(null);
  const [erroPapel, setErroPapel] = useState("");
  const [enviando, setEnviando] = useState(false);

  const papeisGerenciaveis = perfilAtivo ? PAPEIS_GERENCIAVEIS[perfilAtivo] : [];
  const podeGerenciar = (papel: Perfil) => usuario.status === "ATIVO" && papeisGerenciaveis.includes(papel);
  const papeisDisponiveis = usuario.status === "ATIVO"
    ? papeisGerenciaveis.filter((papel) => !usuario.papeis?.some((papelDoUsuario) => papelDoUsuario.papel === papel))
    : [];

  function definirEnvio(emAndamento: boolean) {
    setEnviando(emAndamento);
    aoMudarEnvio(emAndamento);
  }

  /** As rotas de papel não devolvem o usuário: recarrega os detalhes depois de cada alteração. */
  async function alterarPapel(operacao: () => Promise<void>) {
    setErroPapel("");
    definirEnvio(true);
    try {
      await operacao();
      aoAtualizar(await buscarUsuario(usuario.id));
      setNovoPapel("");
      setRemovendoPapel(null);
    } catch (e) {
      setErroPapel(mensagemDeErro(e));
    } finally {
      definirEnvio(false);
    }
  }

  function confirmarAdicaoPapel(evento: FormEvent) {
    evento.preventDefault();
    if (!novoPapel) return;
    const papel = novoPapel;
    void alterarPapel(() => adicionarPapel(usuario.id, papel));
  }

  function confirmarRemocaoPapel() {
    if (!removendoPapel) return;
    const { id } = removendoPapel;
    void alterarPapel(() => removerPapel(id));
  }

  return (
    <div className="space-y-3">
      <h3 className="text-xs font-medium text-muted-foreground">Papéis</h3>
      {usuario.papeis && usuario.papeis.length > 0 ? (
        <ul className="flex flex-wrap gap-2" aria-label="Papéis do usuário">
          {usuario.papeis.map((papelDoUsuario) => {
            const rotulo = ROTULO_PERFIL[papelDoUsuario.papel] ?? papelDoUsuario.papel;
            return (
              <li key={papelDoUsuario.id}>
                <Badge variant="muted" className={podeGerenciar(papelDoUsuario.papel) ? "pr-1" : undefined}>
                  {rotulo}
                  {podeGerenciar(papelDoUsuario.papel) && (
                    <button type="button" className="cursor-pointer rounded p-0.5 hover:bg-background hover:text-destructive disabled:cursor-not-allowed disabled:opacity-50"
                      aria-label={`Remover papel ${rotulo}`} disabled={enviando}
                      onClick={() => { setErroPapel(""); setRemovendoPapel(papelDoUsuario); }}>
                      <X />
                    </button>
                  )}
                </Badge>
              </li>
            );
          })}
        </ul>
      ) : (
        <p className="text-sm text-muted-foreground">Nenhum papel atribuído.</p>
      )}

      {removendoPapel && (
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-destructive/50 p-3 text-sm">
          <span>Remover o papel <strong>{ROTULO_PERFIL[removendoPapel.papel]}</strong> de {usuario.nomeCompleto}?</span>
          <div className="flex gap-2">
            <Button variant="outline" size="sm" onClick={() => setRemovendoPapel(null)} disabled={enviando}>Não</Button>
            <Button variant="destructive" size="sm" onClick={confirmarRemocaoPapel} disabled={enviando}>
              {enviando ? "Removendo…" : "Sim, remover"}
            </Button>
          </div>
        </div>
      )}

      {papeisDisponiveis.length > 0 && (
        <form onSubmit={confirmarAdicaoPapel} className="flex flex-wrap items-end gap-2">
          <div className="space-y-1.5">
            <Label htmlFor="novo-papel" className="text-xs text-muted-foreground">Adicionar papel</Label>
            <NativeSelect id="novo-papel" className="w-44" value={novoPapel}
              onChange={(e) => setNovoPapel(e.target.value as Perfil | "")}>
              <option value="">Selecione…</option>
              {papeisDisponiveis.map((papel) => <option key={papel} value={papel}>{ROTULO_PERFIL[papel]}</option>)}
            </NativeSelect>
          </div>
          <Button type="submit" variant="outline" disabled={!novoPapel || enviando}>
            <Plus />{enviando && !removendoPapel ? "Adicionando…" : "Adicionar"}
          </Button>
        </form>
      )}

      {erroPapel && <p role="alert" className="text-sm text-destructive">{erroPapel}</p>}
    </div>
  );
}
