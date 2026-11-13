import { ChevronLeft, ChevronRight } from "lucide-react";
import { Button } from "@/components/ui/button";

interface PaginacaoProps {
  /** Página atual, começando em 0 (como o Spring Data). */
  pagina: number;
  totalPaginas: number;
  onMudar: (pagina: number) => void;
}

/** Navegação entre páginas de uma listagem paginada. Não aparece quando há uma página só. */
export function Paginacao({ pagina, totalPaginas, onMudar }: PaginacaoProps) {
  if (totalPaginas <= 1) return null;
  return (
    <nav aria-label="Paginação" className="flex items-center justify-between gap-3">
      <Button variant="outline" size="sm" disabled={pagina === 0} onClick={() => onMudar(pagina - 1)}>
        <ChevronLeft />Anterior
      </Button>
      <span className="text-sm text-muted-foreground">Página {pagina + 1} de {totalPaginas}</span>
      <Button variant="outline" size="sm" disabled={pagina + 1 >= totalPaginas} onClick={() => onMudar(pagina + 1)}>
        Próxima<ChevronRight />
      </Button>
    </nav>
  );
}
