import type { ReactNode } from "react";
import { Filter } from "lucide-react";

import { Label } from "@/components/ui/label";
import { cn } from "@/lib/utils";

interface FiltrosProps {
  children: ReactNode;
}

export function Filtros({ children }: FiltrosProps) {
  return (
    <div className="grid gap-4 border-b border-border pb-6 sm:flex sm:flex-wrap sm:items-end">
      <span className="flex items-center gap-2 pb-2 text-sm text-muted-foreground"><Filter size={16} />Filtros</span>
      {children}
    </div>
  );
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
