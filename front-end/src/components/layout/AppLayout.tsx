import { Link, NavLink, Outlet } from "react-router-dom";
import { Building2, LayoutDashboard, LogOut, Repeat } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Button } from "@/components/ui/button";
import { funcionalidadesDoPerfil, type Funcionalidade } from "@/routes/funcionalidades";
import { ROTULO_PERFIL } from "@/services/identidade/tipos";
import { cn } from "@/lib/utils";

const classeItem = "flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium";
const classeLink = ({ isActive }: { isActive: boolean }) =>
  cn(classeItem, isActive ? "bg-accent text-accent-foreground" : "text-foreground hover:bg-muted");

/** Agrupa as funcionalidades pelo grupo do menu, mantendo a ordem do registro. */
function agrupar(funcionalidades: Funcionalidade[]) {
  const grupos = new Map<string, Funcionalidade[]>();
  funcionalidades.forEach((f) => grupos.set(f.grupo, [...(grupos.get(f.grupo) ?? []), f]));
  return [...grupos.entries()];
}

/** Estrutura das telas autenticadas: menu lateral, cabeçalho com o usuário e o conteúdo da rota. */
export function AppLayout() {
  const { sessao, perfilAtivo, sair } = useAuth();
  const funcionalidades = funcionalidadesDoPerfil(perfilAtivo);
  if (!sessao || !perfilAtivo) return null; // as rotas já garantem sessão e perfil

  const iniciais = sessao.usuario.nomeCompleto.split(" ").filter(Boolean).slice(0, 2).map((p) => p[0]).join("").toUpperCase();

  return (
    <div className="flex min-h-screen bg-background">
      <aside className="hidden w-64 shrink-0 flex-col border-r border-border bg-sidebar px-4 py-5 lg:flex">
        <Link to="/" className="mb-8 flex items-center gap-3 px-2">
          <div className="grid size-10 place-items-center rounded-xl bg-primary text-primary-foreground"><Building2 size={22} /></div>
          <div className="leading-tight">
            <strong className="font-display text-lg">Condomínio</strong>
            <p className="text-xs text-muted-foreground">Sistema de gestão</p>
          </div>
        </Link>

        <nav aria-label="Menu principal" className="space-y-6">
          <NavLink to="/" end className={classeLink}><LayoutDashboard size={18} strokeWidth={1.8} />Início</NavLink>
          {agrupar(funcionalidades).map(([grupo, itens]) => (
            <div key={grupo}>
              <p className="mb-2 px-3 text-[11px] font-semibold tracking-widest text-muted-foreground">{grupo}</p>
              {itens.map(({ caminho, titulo, icone: Icone }) => (
                <NavLink key={caminho} to={caminho} end className={classeLink}>
                  <Icone size={18} strokeWidth={1.8} />{titulo}
                </NavLink>
              ))}
            </div>
          ))}
        </nav>

        <div className="mt-auto flex items-center gap-3 rounded-xl border border-border p-3">
          <div className="grid size-9 shrink-0 place-items-center rounded-full bg-secondary text-sm font-semibold text-secondary-foreground">{iniciais}</div>
          <div className="min-w-0 leading-tight">
            <strong className="block truncate text-sm">{sessao.usuario.nomeCompleto}</strong>
            <p className="text-xs text-muted-foreground">{ROTULO_PERFIL[perfilAtivo]}</p>
          </div>
        </div>
      </aside>

      <div className="min-w-0 flex-1">
        <header className="flex min-h-16 flex-wrap items-center gap-2 border-b border-border bg-card px-4 py-3 sm:px-6">
          <Link to="/" className="flex items-center gap-2 text-sm font-medium lg:hidden"><Building2 size={18} />Condomínio</Link>
          <span className="ml-auto hidden text-sm text-muted-foreground sm:inline">
            {sessao.usuario.nomeCompleto} · {ROTULO_PERFIL[perfilAtivo]}
          </span>
          {sessao.papeis.length > 1 && (
            <Button variant="outline" size="sm" asChild className="ml-auto sm:ml-0">
              <Link to="/perfil"><Repeat />Trocar perfil</Link>
            </Button>
          )}
          <Button variant="ghost" size="sm" onClick={sair} className={sessao.papeis.length > 1 ? "" : "ml-auto sm:ml-0"}>
            <LogOut />Sair
          </Button>
          {/* No celular a barra lateral some: o menu aparece aqui */}
          <nav aria-label="Menu" className="flex w-full flex-wrap gap-1 lg:hidden">
            {funcionalidades.map(({ caminho, titulo, icone: Icone }) => (
              <NavLink key={caminho} to={caminho} end className={(estado) => cn(classeLink(estado), "py-1.5")}>
                <Icone size={16} />{titulo}
              </NavLink>
            ))}
          </nav>
        </header>
        <main className="mx-auto max-w-5xl px-4 py-6 sm:px-6 sm:py-8"><Outlet /></main>
      </div>
    </div>
  );
}
