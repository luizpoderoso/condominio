import { useId, useState } from "react";
import * as PopoverPrimitive from "@radix-ui/react-popover";
import { CalendarDays, ChevronLeft, ChevronRight } from "lucide-react";

import { Button } from "@/components/ui/button";
import { MES_VALIDO, mesAtual } from "@/lib/datas";
import { cn } from "@/lib/utils";

const NOMES_DOS_MESES = [
  "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
  "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
];

/** `AAAA-MM` → "Novembro de 2026". */
function descrever(mes: string): string {
  const [ano, numero] = mes.split("-");
  return `${NOMES_DOS_MESES[Number(numero) - 1]} de ${ano}`;
}

interface CampoMesProps {
  /** Vai para o botão do campo, para o `<Label htmlFor>` da tela continuar apontando para ele. */
  id: string;
  /** `""` ou `AAAA-MM`, o mesmo valor que um `<input type="month">` produziria. */
  value: string;
  /** Recebe `AAAA-MM` ao escolher um mês, ou `""` ao limpar. */
  onChange: (mes: string) => void;
  /** Texto exibido quando nenhum mês está escolhido. */
  placeholder?: string;
  className?: string;
  disabled?: boolean;
}

/**
 * Campo de mês com um calendário de meses (o ano no topo, com setas, e os 12 meses numa grade).
 * Substitui o `<input type="month">`, que o Safari e o Firefox de computador não implementam
 * (nesses navegadores ele vira uma caixa de texto comum).
 */
export function CampoMes({ id, value, onChange, placeholder = "Selecione o mês", className, disabled }: CampoMesProps) {
  const escolhido = MES_VALIDO.test(value) ? value : "";
  const [aberto, setAberto] = useState(false);
  const [anoVisivel, setAnoVisivel] = useState(() => Number((escolhido || mesAtual()).slice(0, 4)));
  const idDoValor = useId();
  const hoje = mesAtual();

  // Ao abrir, mostra o ano do mês escolhido (ou o ano atual, se não houver escolha)
  function alternar(abrir: boolean) {
    if (abrir) setAnoVisivel(Number((escolhido || hoje).slice(0, 4)));
    setAberto(abrir);
  }

  function escolher(mes: string) {
    if (mes !== value) onChange(mes);
    setAberto(false);
  }

  return (
    <PopoverPrimitive.Root open={aberto} onOpenChange={alternar}>
      <PopoverPrimitive.Trigger asChild>
        <button
          id={id}
          type="button"
          disabled={disabled}
          aria-describedby={idDoValor}
          className={cn(
            "flex h-9 w-full cursor-pointer items-center justify-between gap-2 rounded-md border border-input bg-card px-3 py-1 text-left text-base shadow-sm sm:text-sm focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50",
            className,
          )}
        >
          <span id={idDoValor} className={cn("truncate", !escolhido && "text-muted-foreground")}>
            {escolhido ? descrever(escolhido) : placeholder}
          </span>
          <CalendarDays className="size-4 shrink-0 text-muted-foreground" />
        </button>
      </PopoverPrimitive.Trigger>

      <PopoverPrimitive.Portal>
        <PopoverPrimitive.Content
          align="start"
          sideOffset={4}
          aria-label="Escolher mês"
          className="z-50 w-64 rounded-lg border bg-card p-3 shadow-lg"
        >
          <div className="mb-2 flex items-center justify-between">
            <Button type="button" variant="ghost" size="sm" aria-label="Ano anterior" onClick={() => setAnoVisivel(anoVisivel - 1)}>
              <ChevronLeft />
            </Button>
            <span className="text-sm font-semibold" aria-live="polite">{anoVisivel}</span>
            <Button type="button" variant="ghost" size="sm" aria-label="Próximo ano" onClick={() => setAnoVisivel(anoVisivel + 1)}>
              <ChevronRight />
            </Button>
          </div>

          <div className="grid grid-cols-3 gap-1">
            {NOMES_DOS_MESES.map((nome, indice) => {
              const mes = `${anoVisivel}-${String(indice + 1).padStart(2, "0")}`;
              const selecionado = mes === escolhido;
              return (
                <button
                  key={nome}
                  type="button"
                  aria-label={`${nome} de ${anoVisivel}`}
                  aria-pressed={selecionado}
                  onClick={() => escolher(mes)}
                  className={cn(
                    "h-9 cursor-pointer rounded-md text-sm transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring",
                    selecionado ? "bg-primary text-primary-foreground" : "hover:bg-muted",
                    !selecionado && mes === hoje && "font-semibold text-primary",
                  )}
                >
                  {nome.slice(0, 3)}
                </button>
              );
            })}
          </div>

          <div className="mt-2 flex justify-between border-t pt-2">
            <Button type="button" variant="ghost" size="sm" onClick={() => escolher("")}>Limpar</Button>
            <Button type="button" variant="ghost" size="sm" onClick={() => escolher(hoje)}>Este mês</Button>
          </div>
        </PopoverPrimitive.Content>
      </PopoverPrimitive.Portal>
    </PopoverPrimitive.Root>
  );
}
