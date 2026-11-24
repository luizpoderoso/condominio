import { useState } from "react";

import { NativeSelect } from "@/components/ui/input";
import { MES_MAXIMO, MES_MINIMO, MES_VALIDO } from "@/lib/datas";
import { cn } from "@/lib/utils";

const NOMES_DOS_MESES = [
  "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
  "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
];

interface Partes {
  mes: string; // "01".."12" ou "" (não escolhido)
  ano: string; // "AAAA" ou "" (não escolhido)
}

const VAZIO: Partes = { mes: "", ano: "" };

function separar(valor: string): Partes {
  if (!MES_VALIDO.test(valor)) return VAZIO;
  const [ano, mes] = valor.split("-");
  return { mes, ano };
}

interface CampoMesProps {
  /** Vai para o select do mês, para o `<Label htmlFor>` da tela continuar apontando para o campo. */
  id: string;
  /** `""` ou `AAAA-MM`, o mesmo valor que um `<input type="month">` produziria. */
  value: string;
  /** Recebe `AAAA-MM` quando mês e ano estão escolhidos, ou `""` quando algum deles está vazio. */
  onChange: (mes: string) => void;
  /** Primeiro mês aceito, em `AAAA-MM`. */
  min?: string;
  /** Último mês aceito, em `AAAA-MM`. */
  max?: string;
  className?: string;
  disabled?: boolean;
}

/**
 * Campo de mês e ano feito com dois selects.
 * Substitui o `<input type="month">`, que o Safari e o Firefox de computador não implementam
 * (nesses navegadores ele vira uma caixa de texto comum).
 */
export function CampoMes({ id, value, onChange, min = MES_MINIMO, max = MES_MAXIMO, className, disabled }: CampoMesProps) {
  // Guarda a escolha parcial (só o mês ou só o ano), que não cabe no valor `AAAA-MM`
  const [partes, setPartes] = useState<Partes>(() => separar(value));
  const [valorAnterior, setValorAnterior] = useState(value);

  // Valor alterado pela tela (preenchimento de um formulário ou limpeza dos filtros)
  if (value !== valorAnterior) {
    setValorAnterior(value);
    if (MES_VALIDO.test(value)) setPartes(separar(value));
    else if (partes.mes !== "" && partes.ano !== "") setPartes(VAZIO); // limpeza: descarta a escolha completa
  }

  const [anoMinimo, mesMinimo] = min.split("-").map(Number);
  const [anoMaximo, mesMaximo] = max.split("-").map(Number);
  const anos = Array.from({ length: anoMaximo - anoMinimo + 1 }, (_, i) => String(anoMinimo + i));

  function foraDaFaixa(numeroDoMes: number): boolean {
    const ano = Number(partes.ano);
    return (ano === anoMinimo && numeroDoMes < mesMinimo) || (ano === anoMaximo && numeroDoMes > mesMaximo);
  }

  function alterar(novas: Partes) {
    setPartes(novas);
    const completo = novas.mes !== "" && novas.ano !== "" ? `${novas.ano}-${novas.mes}` : "";
    const novoValor = completo !== "" && completo >= min && completo <= max ? completo : "";
    if (novoValor !== value) onChange(novoValor);
  }

  return (
    <div className={cn("flex gap-2", className)}>
      <NativeSelect id={id} className="min-w-0 flex-1" disabled={disabled} value={partes.mes}
                    onChange={(e) => alterar({ ...partes, mes: e.target.value })}>
        <option value="">Mês</option>
        {NOMES_DOS_MESES.map((nome, indice) => (
          <option key={nome} value={String(indice + 1).padStart(2, "0")} disabled={foraDaFaixa(indice + 1)}>{nome}</option>
        ))}
      </NativeSelect>
      <NativeSelect aria-label="Ano" className="w-24 shrink-0" disabled={disabled} value={partes.ano}
                    onChange={(e) => alterar({ ...partes, ano: e.target.value })}>
        <option value="">Ano</option>
        {anos.map((ano) => <option key={ano} value={ano}>{ano}</option>)}
      </NativeSelect>
    </div>
  );
}
