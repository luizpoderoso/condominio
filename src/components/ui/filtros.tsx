import type { FormEvent, ReactNode } from "react";
import { Filter } from "lucide-react";

import { Label } from "@/components/ui/label";
import { cn } from "@/lib/utils";

const classeFiltros = "grid gap-4 border-b border-border pb-6 sm:flex sm:flex-wrap sm:items-end";

interface FiltrosProps {
  onSubmit?: (evento: FormEvent<HTMLFormElement>) => void;
  children: ReactNode;
}

export function Filtros({ onSubmit, children }: FiltrosProps) {
  const conteudo = (
    <>
      <span className="flex items-center gap-2 pb-2 text-sm text-muted-foreground"><Filter size={16} />Filtros</span>
      {children}
    </>
  );

  return onSubmit
    ? <form onSubmit={onSubmit} className={classeFiltros}>{conteudo}</form>
    : <div className={classeFiltros}>{conteudo}</div>;
}

interface CampoDeFiltroProps {
  id: string;
  rotulo: string;
  className?: string;
  children: ReactNode;
}

export function CampoDeFiltro({ id, rotulo, className, children }: CampoDeFiltroProps) {
  return (
    <div className={cn("space-y-1.5", className)}>
      <Label htmlFor={id} className="text-xs text-muted-foreground">{rotulo}</Label>
      {children}
    </div>
  );
}
