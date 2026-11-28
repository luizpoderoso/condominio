import { useState } from "react";
import { CircleCheck } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { iniciais } from "@/lib/utils";
import { ROTULO_PERFIL } from "@/services/identidade/tipos";
import { TelaAtualizarDadosCadastrais } from "./TelaAtualizarDadosCadastrais";
import { TelaInativarPropriaConta } from "./TelaInativarPropriaConta";

/** Minha conta: dados do usuário logado, atualização dos dados cadastrais e inativação da própria conta. */
export default function TelaMinhaConta() {
  const { sessao, perfilAtivo } = useAuth();
  const [sucesso, setSucesso] = useState("");

  if (!sessao || !perfilAtivo) return null; // as rotas já garantem sessão e perfil
  const { nomeCompleto, email } = sessao.usuario;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-semibold">Minha conta</h1>
        <p className="text-sm text-muted-foreground">Seus dados de acesso ao sistema.</p>
      </div>

      {sucesso && <Alert><CircleCheck className="size-4" /><AlertDescription>{sucesso}</AlertDescription></Alert>}

      <Card>
        <CardHeader className="flex-row flex-wrap items-center gap-4 space-y-0">
          <div className="grid size-12 shrink-0 place-items-center rounded-full bg-secondary text-base font-semibold text-secondary-foreground">
            {iniciais(nomeCompleto)}
          </div>
          <div className="min-w-0 flex-1 space-y-1.5">
            <CardTitle className="truncate text-lg">{nomeCompleto}</CardTitle>
            <Badge>{ROTULO_PERFIL[perfilAtivo]}</Badge>
          </div>
          <TelaAtualizarDadosCadastrais aoAbrir={() => setSucesso("")} aoSalvar={() => setSucesso("Dados atualizados com sucesso.")} />
        </CardHeader>
        <CardContent>
          <dl className="grid gap-4 border-t border-border pt-6 sm:grid-cols-2">
            <div className="space-y-1">
              <dt className="text-xs font-medium text-muted-foreground">E-mail</dt>
              <dd className="break-all text-sm">{email}</dd>
            </div>
          </dl>
        </CardContent>
      </Card>

      <TelaInativarPropriaConta />
    </div>
  );
}
