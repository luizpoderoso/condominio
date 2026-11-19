import { useMemo, useState, type KeyboardEvent, type ReactNode } from "react";
import { Search } from "lucide-react";
import { Input } from "@/components/ui/input";
import { filtrarUnidades, rotuloUnidade, type UnidadeIdentificada } from "@/lib/unidades";
import { cn } from "@/lib/utils";

/** Quantas sugestões aparecem de cada vez; para ver outras, o porteiro continua digitando. */
const MAXIMO_DE_SUGESTOES = 8;

interface BuscaDeUnidadeProps<T extends UnidadeIdentificada> {
  /** Id do campo, para o <Label htmlFor> da tela. */
  id: string;
  unidades: T[];
  /** Id da unidade escolhida, ou "" se nenhuma. */
  valor: string;
  aoSelecionar: (idUnidade: string) => void;
  /** Informação extra exibida ao lado de cada sugestão (ex.: um selo de inadimplente). */
  detalheDaSugestao?: (unidade: T) => ReactNode;
}

/**
 * Campo de busca de unidade habitacional: o porteiro digita o número e/ou o bloco
 * ("101", "a 101", "bloco b") e escolhe numa lista curta, com o mouse ou com as setas + Enter.
 */
export function BuscaDeUnidade<T extends UnidadeIdentificada>({ id, unidades, valor, aoSelecionar, detalheDaSugestao }: BuscaDeUnidadeProps<T>) {
  const escolhida = unidades.find((unidade) => unidade.id === valor);
  const [texto, setTexto] = useState(escolhida ? rotuloUnidade(escolhida) : "");
  const [aberta, setAberta] = useState(false);
  const [destaque, setDestaque] = useState(0);

  const encontradas = useMemo(() => filtrarUnidades(unidades, texto), [unidades, texto]);
  const sugestoes = encontradas.slice(0, MAXIMO_DE_SUGESTOES);
  const idLista = `${id}-sugestoes`;
  const idOpcao = (u: T) => `${idLista}-${u.id}`;
  const mostrarLista = aberta && texto.trim() !== "";

  function escolher(unidade: T) {
    setTexto(rotuloUnidade(unidade));
    setAberta(false);
    aoSelecionar(unidade.id);
  }

  function digitar(novoTexto: string) {
    setTexto(novoTexto);
    setAberta(true);
    setDestaque(0);
    if (valor) aoSelecionar("");
  }

  function teclar(evento: KeyboardEvent<HTMLInputElement>) {
    if (evento.key === "ArrowDown" || evento.key === "ArrowUp") {
      evento.preventDefault();
      if (!mostrarLista) {
        setAberta(true);
        return;
      }
      const passo = evento.key === "ArrowDown" ? 1 : -1;
      setDestaque((atual) => Math.min(Math.max(atual + passo, 0), sugestoes.length - 1));
    } else if (evento.key === "Enter" && mostrarLista && sugestoes.length > 0) {
      evento.preventDefault(); // escolhe a sugestão em vez de enviar o formulário
      escolher(sugestoes[destaque] ?? sugestoes[0]);
    } else if (evento.key === "Escape" && mostrarLista) {
      setAberta(false);
    }
  }

  return (
    <div className="space-y-1">
      <div className="relative">
        <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          id={id}
          role="combobox"
          aria-expanded={mostrarLista}
          aria-controls={idLista}
          aria-autocomplete="list"
          aria-activedescendant={mostrarLista && sugestoes[destaque] ? idOpcao(sugestoes[destaque]) : undefined}
          autoComplete="off"
          placeholder="Digite o número ou o bloco (ex.: 101 A)"
          className="pl-9"
          value={texto}
          onChange={(e) => digitar(e.target.value)}
          onKeyDown={teclar}
          onFocus={() => setAberta(true)}
          onBlur={() => setAberta(false)}
        />
      </div>

      {mostrarLista && sugestoes.length > 0 && (
        <ul id={idLista} role="listbox" aria-label="Unidades encontradas"
          className="max-h-56 overflow-y-auto rounded-md border bg-card p-1 shadow-sm">
          {sugestoes.map((unidade, i) => (
            <li
              key={unidade.id}
              id={idOpcao(unidade)}
              role="option"
              aria-selected={i === destaque}
              className={cn("flex cursor-pointer items-center justify-between gap-2 rounded-sm px-3 py-2 text-sm", i === destaque && "bg-accent text-accent-foreground")}
              onMouseDown={(e) => e.preventDefault()} // mantém o foco no campo até a escolha
              onMouseEnter={() => setDestaque(i)}
              onClick={() => escolher(unidade)}
            >
              <span>{rotuloUnidade(unidade)}</span>
              {detalheDaSugestao?.(unidade)}
            </li>
          ))}
        </ul>
      )}
      {mostrarLista && encontradas.length > MAXIMO_DE_SUGESTOES && (
        <p className="text-xs text-muted-foreground">
          Mostrando {MAXIMO_DE_SUGESTOES} de {encontradas.length} unidades. Continue digitando para refinar.
        </p>
      )}
      {mostrarLista && encontradas.length === 0 && (
        <p className="text-sm text-muted-foreground">Nenhuma unidade encontrada para “{texto.trim()}”.</p>
      )}
    </div>
  );
}

/**
 * Para usar no onEscapeKeyDown do DialogContent: com a lista de sugestões aberta,
 * Esc fecha só a lista, e não o diálogo inteiro.
 */
export function manterDialogoComListaAberta(evento: globalThis.KeyboardEvent) {
  const campo = document.activeElement;
  if (campo?.getAttribute("role") === "combobox" && campo.getAttribute("aria-expanded") === "true") {
    evento.preventDefault();
  }
}
