import { Link } from "react-router-dom";
import { useAuth } from "@/auth/AuthProvider";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { funcionalidadesDoPerfil } from "@/routes/funcionalidades";
import { ROTULO_PERFIL } from "@/services/identidade/tipos";

/** Painel inicial: mostra as funcionalidades disponíveis para o perfil ativo. */
export default function InicioPage() {
  const { sessao, perfilAtivo } = useAuth();
  const funcionalidades = funcionalidadesDoPerfil(perfilAtivo);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-semibold">Olá, {sessao?.usuario.nomeCompleto.split(" ")[0]}</h1>
        <p className="text-sm text-muted-foreground">
          Você está usando o sistema como <strong>{perfilAtivo && ROTULO_PERFIL[perfilAtivo]}</strong>.
        </p>
      </div>

      {funcionalidades.length === 0 ? (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">
          Ainda não há funcionalidades disponíveis para este perfil.
        </p>
      ) : (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {funcionalidades.map(({ caminho, titulo, descricao, icone: Icone }) => (
            <li key={caminho}>
              <Link to={caminho} className="block h-full rounded-xl transition-shadow hover:shadow-md">
                <Card className="h-full">
                  <CardHeader>
                    <span className="mb-2 grid size-10 place-items-center rounded-lg bg-accent text-accent-foreground"><Icone size={20} /></span>
                    <CardTitle>{titulo}</CardTitle>
                    <CardDescription>{descricao}</CardDescription>
                  </CardHeader>
                </Card>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
