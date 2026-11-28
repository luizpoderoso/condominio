import { useEffect } from "react";
import { ExternalLink } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogTitle } from "@/components/ui/dialog";
import { formatarMes } from "@/lib/datas";
import { formatarMoeda } from "@/lib/moeda";
import type { Cobranca, PagamentoCobranca } from "@/services/financas/tipos";

const INTERVALO_CONSULTA_PAGAMENTO_MS = 5000;

export type PagamentoAberto = { cobranca: Cobranca; pagamento: PagamentoCobranca };

interface Props {
  pagamentoAberto: PagamentoAberto | null;
  cobrancas: Cobranca[] | undefined;
  aoAtualizarSituacao: () => void;
  aoFechar: () => void;
  aoConfirmar: (paga: Cobranca) => void;
}

export function TelaPagarCobranca({ pagamentoAberto, cobrancas, aoAtualizarSituacao, aoFechar, aoConfirmar }: Props) {
  // Com o pagamento aberto, reconsulta a listagem até o gateway confirmar
  useEffect(() => {
    if (!pagamentoAberto) return;
    const intervalo = setInterval(aoAtualizarSituacao, INTERVALO_CONSULTA_PAGAMENTO_MS);
    return () => clearInterval(intervalo);
  }, [pagamentoAberto, aoAtualizarSituacao]);

  // Confirmado pelo gateway: a listagem traz a cobrança como paga e o pagamento se encerra
  useEffect(() => {
    if (!pagamentoAberto || !cobrancas) return;
    const atual = cobrancas.find((candidata) => candidata.idCobranca === pagamentoAberto.cobranca.idCobranca);
    if (atual?.status === "PAGA") aoConfirmar(atual);
  }, [cobrancas, pagamentoAberto, aoConfirmar]);

  return (
    <Dialog open={pagamentoAberto !== null} onOpenChange={(aberto) => { if (!aberto) aoFechar(); }}>
      <DialogContent>
        <DialogTitle>Pagar cobrança</DialogTitle>
        {pagamentoAberto && (
          <div className="space-y-4">
            <DialogDescription>
              {formatarMoeda(pagamentoAberto.pagamento.valor)} · {formatarMes(pagamentoAberto.cobranca.mesReferencia)} · Unidade {pagamentoAberto.cobranca.unidadeNome}
            </DialogDescription>

            <Button asChild>
              <a href={pagamentoAberto.pagamento.linkPagamento} target="_blank" rel="noopener noreferrer"><ExternalLink />Ir para o pagamento</a>
            </Button>

            {pagamentoAberto.pagamento.expiraEm && (
              <p className="text-sm text-muted-foreground">
                Válido até {new Date(pagamentoAberto.pagamento.expiraEm).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" })}. Passado o prazo, abra o pagamento de novo para receber um novo link.
              </p>
            )}

            <p className="rounded-lg bg-muted p-3 text-sm">
              A cobrança só passa a Paga quando o banco confirmar o pagamento. Esta tela se atualiza sozinha.
            </p>

            <DialogFooter className="gap-2">
              <Button type="button" variant="outline" onClick={aoAtualizarSituacao}>Atualizar situação</Button>
              <Button type="button" onClick={aoFechar}>Fechar</Button>
            </DialogFooter>
          </div>
        )}
      </DialogContent>
    </Dialog>
  );
}
