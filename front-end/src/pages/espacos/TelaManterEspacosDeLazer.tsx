import { useEffect, useState, type FormEvent } from "react";
import { Ban, CalendarDays, CircleCheck, Clock, Pencil, Plus, RotateCcw, Search, Trash2, Trees, TriangleAlert, Users } from "lucide-react";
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
import { dataDeHoje, formatarHorario } from "@/lib/datas";
import { mensagemDeErro as mensagem } from "@/services/api";
import {
  ativarEspaco, cadastrarEspaco, consultarDisponibilidade, editarEspaco, inativarEspaco, listarEspacos,
} from "@/services/espacos/espacosService";
import type { EspacoDeLazerDetalhe, StatusAtividade, Turno, TurnoDisponibilidade } from "@/services/espacos/tipos";
import type { Pagina } from "@/services/comunicacao/tipos";

/** 12 cartões fecham linhas completas na grade de 2 ou 3 colunas. */
const TAMANHO_PAGINA = 12;
/** Tamanho máximo do nome do espaço (coluna `nome VARCHAR(50)`). */
const MAX_NOME = 50;

type Alteracao = { espaco: EspacoDeLazerDetalhe; operacao: "ativar" | "inativar" };

/** Turno no formulário: `id` só existe nos turnos já gravados; horários no formato `HH:mm`. */
type TurnoForm = { chave: number; id?: string; inicio: string; termino: string };
type Formulario = { espaco: EspacoDeLazerDetalhe | null; nome: string; capacidade: string; turnos: TurnoForm[] };

let proximaChave = 0;
const turnoForm = (t?: Turno): TurnoForm => ({
  chave: proximaChave++,
  id: t?.id,
  inicio: t ? formatarHorario(t.horarioInicio) : "",
  termino: t ? formatarHorario(t.horarioTermino) : "",
});

const descreverTurno = (t: Turno) => `${formatarHorario(t.horarioInicio)} – ${formatarHorario(t.horarioTermino)}`;

/**
 * Manter Espaços de Lazer e Visualizar Espaços de Lazer.
 * Todos os perfis consultam os espaços (ativos e inativos), seus turnos e a disponibilidade por data;
 * só Síndico e Administrador cadastram, editam, inativam e reativam.
 */
export default function TelaManterEspacosDeLazer() {
  const { perfilAtivo } = useAuth();
  const podeGerenciar = perfilAtivo === "SINDICO" || perfilAtivo === "ADMINISTRADOR";

  const [pagina, setPagina] = useState<Pagina<EspacoDeLazerDetalhe> | null>(null);
  const [numeroPagina, setNumeroPagina] = useState(0);
  const [filtros, setFiltros] = useState({ busca: "", status: "" as StatusAtividade | "" });
  const [recarga, setRecarga] = useState(0); // muda a cada gravação/alteração para refazer a consulta
  const [erroLista, setErroLista] = useState("");
  const [sucesso, setSucesso] = useState("");

  const [detalhado, setDetalhado] = useState<EspacoDeLazerDetalhe | null>(null);
  const [formulario, setFormulario] = useState<Formulario | null>(null);
  const [alteracao, setAlteracao] = useState<Alteracao | null>(null);
  const [erroAlteracao, setErroAlteracao] = useState("");
  const [enviandoAlteracao, setEnviandoAlteracao] = useState(false);

  useEffect(() => {
    let atual = true; // descarta respostas de consultas antigas enquanto o usuário digita
    listarEspacos({ busca: filtros.busca.trim(), status: filtros.status || undefined, page: numeroPagina, size: TAMANHO_PAGINA })
      .then((resultado) => {
        if (!atual) return;
        // A última página ficou vazia (ex.: o espaço saiu do filtro de status): volta para a nova última página
        if (resultado.content.length === 0 && numeroPagina > 0) {
          setNumeroPagina(Math.max(resultado.totalPages - 1, 0));
          return;
        }
        setErroLista("");
        setPagina(resultado);
      })
      .catch((e) => { if (atual) { setPagina(null); setErroLista(mensagem(e)); } });
    return () => { atual = false; };
  }, [filtros, numeroPagina, recarga]);

  function alterarFiltros(novos: typeof filtros) {
    setFiltros(novos);
    setNumeroPagina(0); // outro filtro, outra lista: volta para a primeira página
  }

  function abrirFormulario(espaco: EspacoDeLazerDetalhe | null) {
    setFormulario(espaco
      ? { espaco, nome: espaco.nome, capacidade: String(espaco.capacidadeMaxima), turnos: espaco.turnos.map(turnoForm) }
      : { espaco: null, nome: "", capacidade: "", turnos: [turnoForm()] });
  }

  function aoSalvar(espaco: EspacoDeLazerDetalhe, editando: boolean) {
    setFormulario(null);
    setSucesso(editando ? `Espaço ${espaco.nome} atualizado.` : `Espaço ${espaco.nome} cadastrado.`);
    setRecarga((contador) => contador + 1);
  }

  function abrirAlteracao(espaco: EspacoDeLazerDetalhe, operacao: Alteracao["operacao"]) {
    setErroAlteracao("");
    setAlteracao({ espaco, operacao });
  }

  async function confirmarAlteracao() {
    if (!alteracao) return;
    const { espaco, operacao } = alteracao;
    setEnviandoAlteracao(true);
    try {
      if (operacao === "inativar") {
        await inativarEspaco(espaco.id);
        setSucesso(`Espaço ${espaco.nome} inativado. Ele não aceitará novas reservas.`);
      } else {
        await ativarEspaco(espaco.id);
        setSucesso(`Espaço ${espaco.nome} reativado.`);
      }
      setAlteracao(null);
      setRecarga((contador) => contador + 1);
    } catch (e) {
      setErroAlteracao(mensagem(e));
    } finally {
      setEnviandoAlteracao(false);
    }
  }

  const inativando = alteracao?.operacao === "inativar";
  const espacos = pagina?.content;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-xs font-semibold uppercase tracking-widest text-primary">Espaços</p>
          <h1 className="font-display text-3xl font-semibold">Espaços de lazer</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            {podeGerenciar
              ? "Cadastre, edite, inative e reative os espaços de lazer e seus turnos."
              : "Consulte os espaços de lazer, seus turnos e a disponibilidade por data."}
          </p>
        </div>
        {podeGerenciar && <Button onClick={() => abrirFormulario(null)}><Plus />Novo espaço</Button>}
      </div>

      <Filtros>
        <CampoDeFiltro id="filtro-busca" rotulo="Nome do espaço" className="sm:w-56">
          <div className="relative">
            <Search size={14} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-muted-foreground" />
            <Input id="filtro-busca" className="pl-8" placeholder="Ex.: Salão" value={filtros.busca}
              onChange={(e) => alterarFiltros({ ...filtros, busca: e.target.value })} />
          </div>
        </CampoDeFiltro>
        <CampoDeFiltro id="filtro-status" rotulo="Status" className="sm:w-40">
          <NativeSelect id="filtro-status" value={filtros.status}
            onChange={(e) => alterarFiltros({ ...filtros, status: e.target.value as StatusAtividade | "" })}>
            <option value="">Todos</option>
            <option value="ATIVO">Ativos</option>
            <option value="INATIVO">Inativos</option>
          </NativeSelect>
        </CampoDeFiltro>
      </Filtros>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}
      {erroLista && <Alert variant="destructive"><TriangleAlert className="size-4" /><AlertDescription>{erroLista}</AlertDescription></Alert>}

      {espacos && espacos.length === 0 && (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">Nenhum espaço de lazer encontrado.</p>
      )}

      <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3" aria-label="Lista de espaços de lazer">
        {espacos?.map((espaco) => (
          <li key={espaco.id}>
            <Card className={espaco.status === "INATIVO" ? "h-full opacity-70" : "h-full"}>
              <CardContent className="flex h-full flex-col gap-3 p-4 sm:p-5">
                <div className="flex items-start gap-3">
                  <div className="grid size-10 shrink-0 place-items-center rounded-lg bg-accent text-accent-foreground"><Trees size={18} /></div>
                  <div className="min-w-0">
                    <strong className="block text-base">{espaco.nome}</strong>
                    <span className="flex items-center gap-1.5 text-sm text-muted-foreground"><Users size={14} />Até {espaco.capacidadeMaxima} pessoas</span>
                  </div>
                </div>
                <div>
                  {espaco.status === "ATIVO"
                    ? <Badge><CircleCheck />Ativo</Badge>
                    : <Badge variant="muted"><Ban />Inativo</Badge>}
                </div>
                <ul className="flex flex-wrap gap-1.5" aria-label={`Turnos de ${espaco.nome}`}>
                  {espaco.turnos.map((turno) => (
                    <li key={turno.id} className="flex items-center gap-1 rounded-md bg-muted px-2 py-0.5 text-xs text-muted-foreground">
                      <Clock size={12} />{descreverTurno(turno)}
                    </li>
                  ))}
                </ul>
                <div className="mt-auto flex flex-wrap justify-end gap-2 pt-1">
                  <Button variant="outline" size="sm" onClick={() => setDetalhado(espaco)} aria-label={`Ver disponibilidade de ${espaco.nome}`}>
                    <CalendarDays />Disponibilidade
                  </Button>
                  {podeGerenciar && (
                    <>
                      <Button variant="outline" size="sm" onClick={() => abrirFormulario(espaco)} aria-label={`Editar ${espaco.nome}`}>
                        <Pencil />Editar
                      </Button>
                      {espaco.status === "ATIVO" ? (
                        <Button variant="outline" size="sm" className="text-destructive" onClick={() => abrirAlteracao(espaco, "inativar")}
                          aria-label={`Inativar ${espaco.nome}`}>
                          <Ban />Inativar
                        </Button>
                      ) : (
                        <Button variant="outline" size="sm" onClick={() => abrirAlteracao(espaco, "ativar")} aria-label={`Reativar ${espaco.nome}`}>
                          <RotateCcw />Reativar
                        </Button>
                      )}
                    </>
                  )}
                </div>
              </CardContent>
            </Card>
          </li>
        ))}
      </ul>

      {pagina && <Paginacao pagina={pagina.number} totalPaginas={pagina.totalPages} onMudar={setNumeroPagina} />}

      {detalhado && <DialogoDisponibilidade espaco={detalhado} aoFechar={() => setDetalhado(null)} />}

      {formulario && (
        <DialogoFormulario inicial={formulario} aoFechar={() => setFormulario(null)} aoSalvar={aoSalvar} />
      )}

      <Dialog open={Boolean(alteracao)} onOpenChange={(aberto) => { if (!aberto && !enviandoAlteracao) setAlteracao(null); }}>
        <DialogContent>
          {inativando && <div className="grid size-11 place-items-center rounded-lg bg-warning text-warning-foreground"><TriangleAlert size={22} /></div>}
          <DialogTitle>{inativando ? "Inativar espaço?" : "Reativar espaço?"}</DialogTitle>
          <DialogDescription>
            {alteracao && (inativando
              ? <>O espaço {alteracao.espaco.nome} deixará de aceitar novas reservas. Não é possível inativar enquanto houver reservas ativas de hoje em diante. O histórico é preservado, e ele pode ser reativado depois.</>
              : <>O espaço {alteracao.espaco.nome} voltará a aceitar reservas.</>)}
          </DialogDescription>
          {erroAlteracao && <p role="alert" className="text-sm text-destructive">{erroAlteracao}</p>}
          <DialogFooter className="gap-2">
            <Button variant="outline" onClick={() => setAlteracao(null)} disabled={enviandoAlteracao}>Voltar</Button>
            {inativando
              ? <Button variant="destructive" onClick={confirmarAlteracao} disabled={enviandoAlteracao}><Ban />Confirmar inativação</Button>
              : <Button onClick={confirmarAlteracao} disabled={enviandoAlteracao}><RotateCcw />Confirmar reativação</Button>}
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}

/** Turnos do espaço na data escolhida, marcados como livres ou ocupados. */
function DialogoDisponibilidade({ espaco, aoFechar }: { espaco: EspacoDeLazerDetalhe; aoFechar: () => void }) {
  const [data, setData] = useState(dataDeHoje());
  const [turnos, setTurnos] = useState<TurnoDisponibilidade[] | null>(null);
  const [erro, setErro] = useState("");

  useEffect(() => {
    if (!data) return;
    let atual = true;
    setTurnos(null);
    consultarDisponibilidade(espaco.id, data)
      .then((lista) => { if (atual) { setErro(""); setTurnos(lista); } })
      .catch((e) => { if (atual) setErro(mensagem(e)); });
    return () => { atual = false; };
  }, [espaco.id, data]);

  return (
    <Dialog open onOpenChange={(aberto) => { if (!aberto) aoFechar(); }}>
      <DialogContent>
        <DialogTitle>{espaco.nome}</DialogTitle>
        <DialogDescription>
          Capacidade para até {espaco.capacidadeMaxima} pessoas.
          {espaco.status === "INATIVO" && " Espaço inativo: não aceita novas reservas."}
        </DialogDescription>
        <div className="space-y-2">
          <Label htmlFor="data-disponibilidade">Data</Label>
          <Input id="data-disponibilidade" type="date" className="w-44" value={data} onChange={(e) => setData(e.target.value)} />
        </div>
        {erro && <p role="alert" className="text-sm text-destructive">{erro}</p>}
        <ul className="space-y-2" aria-label="Disponibilidade dos turnos">
          {turnos?.map((turno) => (
            <li key={turno.id} className="flex items-center justify-between rounded-lg border px-3 py-2 text-sm">
              <span className="flex items-center gap-2"><Clock size={14} />{descreverTurno(turno)}</span>
              {turno.disponivel ? <Badge>Livre</Badge> : <Badge variant="muted">Ocupado</Badge>}
            </li>
          ))}
        </ul>
        <DialogFooter>
          <Button variant="outline" onClick={aoFechar}>Fechar</Button>
        </DialogFooter>
      </DialogContent>
    </Dialog>
  );
}

/** Cadastro (sem `espaco`) ou edição de um espaço de lazer e seus turnos. */
function DialogoFormulario({ inicial, aoFechar, aoSalvar }: {
  inicial: Formulario;
  aoFechar: () => void;
  aoSalvar: (espaco: EspacoDeLazerDetalhe, editando: boolean) => void;
}) {
  const [form, setForm] = useState(inicial);
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);
  const editando = Boolean(form.espaco);

  const alterarTurno = (chave: number, campos: Partial<TurnoForm>) =>
    setForm({ ...form, turnos: form.turnos.map((turno) => (turno.chave === chave ? { ...turno, ...campos } : turno)) });

  async function salvar(evento: FormEvent) {
    evento.preventDefault();
    setErro("");
    setEnviando(true);
    const dados = {
      nome: form.nome.trim(),
      capacidadeMaxima: Number(form.capacidade),
      turnos: form.turnos.map((turno) => ({ id: turno.id, horarioInicio: turno.inicio, horarioTermino: turno.termino })),
    };
    try {
      const espaco = form.espaco ? await editarEspaco(form.espaco.id, dados) : await cadastrarEspaco(dados);
      aoSalvar(espaco, editando);
    } catch (e) {
      setErro(mensagem(e));
    } finally {
      setEnviando(false);
    }
  }

  const podeSalvar = form.nome.trim() !== ""
    && Number(form.capacidade) > 0
    && form.turnos.length > 0
    && form.turnos.every((turno) => turno.inicio && turno.termino)
    && !enviando;

  return (
    <Dialog open onOpenChange={(aberto) => { if (!aberto && !enviando) aoFechar(); }}>
      <DialogContent>
        <DialogTitle>{editando ? "Editar espaço de lazer" : "Novo espaço de lazer"}</DialogTitle>
        <DialogDescription>
          {editando
            ? "Turnos que já têm reservas não podem ser removidos nem ter o horário alterado."
            : "O espaço é cadastrado como ativo. O nome não pode se repetir."}
        </DialogDescription>
        <form onSubmit={salvar} className="space-y-4">
          <div className="space-y-2">
            <Label htmlFor="nome-espaco">Nome do espaço</Label>
            <Input id="nome-espaco" placeholder="Ex.: Salão de Festas" maxLength={MAX_NOME} value={form.nome}
              onChange={(e) => setForm({ ...form, nome: e.target.value })} />
            <p className="text-right text-xs text-muted-foreground">{form.nome.length}/{MAX_NOME}</p>
          </div>
          <div className="space-y-2">
            <Label htmlFor="capacidade-espaco">Capacidade máxima (pessoas)</Label>
            <Input id="capacidade-espaco" type="number" min={1} className="w-32" value={form.capacidade}
              onChange={(e) => setForm({ ...form, capacidade: e.target.value })} />
          </div>
          <fieldset className="space-y-2">
            <legend className="text-sm font-medium">Turnos</legend>
            {form.turnos.map((turno, i) => (
              <div key={turno.chave} className="flex flex-wrap items-end gap-2">
                <div className="space-y-1">
                  <Label htmlFor={`inicio-${turno.chave}`} className="text-xs text-muted-foreground">Início do turno {i + 1}</Label>
                  <Input id={`inicio-${turno.chave}`} type="time" className="w-32" value={turno.inicio}
                    onChange={(e) => alterarTurno(turno.chave, { inicio: e.target.value })} />
                </div>
                <div className="space-y-1">
                  <Label htmlFor={`termino-${turno.chave}`} className="text-xs text-muted-foreground">Término do turno {i + 1}</Label>
                  <Input id={`termino-${turno.chave}`} type="time" className="w-32" value={turno.termino}
                    onChange={(e) => alterarTurno(turno.chave, { termino: e.target.value })} />
                </div>
                <Button type="button" variant="outline" size="sm" disabled={form.turnos.length === 1}
                  aria-label={`Remover turno ${i + 1}`}
                  onClick={() => setForm({ ...form, turnos: form.turnos.filter((outro) => outro.chave !== turno.chave) })}>
                  <Trash2 />
                </Button>
              </div>
            ))}
            <Button type="button" variant="outline" size="sm"
              onClick={() => setForm({ ...form, turnos: [...form.turnos, turnoForm()] })}>
              <Plus />Adicionar turno
            </Button>
          </fieldset>
          {erro && <p role="alert" className="text-sm text-destructive">{erro}</p>}
          <DialogFooter className="gap-2">
            <Button type="button" variant="outline" onClick={aoFechar} disabled={enviando}>Cancelar</Button>
            <Button type="submit" disabled={!podeSalvar}>
              {enviando ? "Salvando…" : editando ? "Salvar alterações" : "Cadastrar"}
            </Button>
          </DialogFooter>
        </form>
      </DialogContent>
    </Dialog>
  );
}
