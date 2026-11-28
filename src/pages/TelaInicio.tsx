import { Link } from "react-router-dom";
import { useAuth } from "@/auth/AuthProvider";
import { Card } from "@/components/ui/card";
import { agruparFuncionalidades, funcionalidadesDoPerfil } from "@/routes/funcionalidades";
import { ROTULO_PERFIL } from "@/services/identidade/tipos";

/** Painel inicial: as funcionalidades do perfil ativo, agrupadas por módulo na mesma ordem do menu lateral. */
export default function TelaInicio() {
  const { sessao, perfilAtivo } = useAuth();
  const grupos = agruparFuncionalidades(funcionalidadesDoPerfil(perfilAtivo));

  return (
    <div className="space-y-8">
      <div>
        <h1 className="font-display text-2xl font-semibold">Olá, {sessao?.usuario.nomeCompleto.split(" ")[0]}</h1>
        <p className="text-sm text-muted-foreground">
          Você está usando o sistema como <strong>{perfilAtivo && ROTULO_PERFIL[perfilAtivo]}</strong>.
        </p>
      </div>

      {grupos.length === 0 ? (
        <p className="rounded-xl border border-dashed p-10 text-center text-sm text-muted-foreground">
          Ainda não há funcionalidades disponíveis para este perfil.
        </p>
      ) : (
        grupos.map(([grupo, itens]) => {
          const idTitulo = `grupo-${grupo}`;
          return (
            <section key={grupo} aria-labelledby={idTitulo} className="space-y-3">
              <h2 id={idTitulo} className="text-[11px] font-semibold tracking-widest text-muted-foreground">{grupo}</h2>
              <ul className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3 2xl:grid-cols-4">
                {itens.map(({ caminho, titulo, descricao, icone: Icone }) => (
                  <li key={caminho}>
                    <Link to={caminho} className="block h-full rounded-xl transition-shadow hover:shadow-md focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring">
                      <Card className="h-full p-4">
                        <div className="flex items-center gap-3">
                          <span className="grid size-8 shrink-0 place-items-center rounded-lg bg-accent text-accent-foreground"><Icone size={16} /></span>
                          <h3 className="font-semibold leading-tight">{titulo}</h3>
                        </div>
                        {/* Descrição limitada a 2 linhas para os cartões terem a mesma altura; o texto completo fica no title */}
                        <p className="mt-2 line-clamp-2 text-sm text-muted-foreground" title={descricao}>{descricao}</p>
                      </Card>
                    </Link>
                  </li>
                ))}
              </ul>
            </section>
          );
        })
      )}
    </div>
  );
}
