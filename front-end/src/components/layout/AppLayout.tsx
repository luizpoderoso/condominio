import { useState } from "react";
import { Link, NavLink, Outlet } from "react-router-dom";
import * as DialogPrimitive from "@radix-ui/react-dialog";
import { Building2, LayoutDashboard, LogOut, Menu, X } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Button } from "@/components/ui/button";
import { agruparFuncionalidades, CAMINHO_MINHA_CONTA, funcionalidadesDoPerfil, type Funcionalidade } from "@/routes/funcionalidades";
import { ROTULO_PERFIL, type Perfil } from "@/services/identidade/tipos";
import { cn, iniciais } from "@/lib/utils";

const classeItem = "flex items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium";
const classeLink = ({ isActive }: { isActive: boolean }) =>
  cn(classeItem, isActive ? "bg-accent text-accent-foreground" : "text-foreground hover:bg-muted");

interface ConteudoDoMenuProps {
  nomeCompleto: string;
  perfil: Perfil;
  funcionalidades: Funcionalidade[];
  aoNavegar?: () => void;
}

function ConteudoDoMenu({ nomeCompleto, perfil, funcionalidades, aoNavegar }: ConteudoDoMenuProps) {
  return (
    <>
      <Link to="/" onClick={aoNavegar} className="mb-8 flex shrink-0 items-center gap-3 px-2">
        <div className="grid size-10 place-items-center rounded-xl bg-primary text-primary-foreground"><Building2 size={22} /></div>
        <div className="leading-tight">
          <strong className="font-display text-lg">Condomínio</strong>
          <p className="text-xs text-muted-foreground">Sistema de gestão</p>
        </div>
      </Link>

      <nav aria-label="Menu principal" className="-mx-1 mb-4 min-h-0 flex-1 space-y-6 overflow-y-auto px-1">
        <NavLink to="/" end onClick={aoNavegar} className={classeLink}><LayoutDashboard size={18} strokeWidth={1.8} />Início</NavLink>
        {agruparFuncionalidades(funcionalidades).map(([grupo, itens]) => (
          <div key={grupo}>
            <p className="mb-2 px-3 text-[11px] font-semibold tracking-widest text-muted-foreground">{grupo}</p>
            {itens.map(({ caminho, titulo, icone: Icone }) => (
              <NavLink key={caminho} to={caminho} end onClick={aoNavegar} className={classeLink}>
                <Icone size={18} strokeWidth={1.8} />{titulo}
              </NavLink>
            ))}
          </div>
        ))}
      </nav>

      <NavLink
        to={CAMINHO_MINHA_CONTA}
        title="Minha conta"
        onClick={aoNavegar}
        className={({ isActive }) => cn("flex shrink-0 items-center gap-3 rounded-xl border border-border p-3 transition-colors", isActive ? "bg-accent" : "hover:bg-muted")}
      >
        <div className="grid size-9 shrink-0 place-items-center rounded-full bg-secondary text-sm font-semibold text-secondary-foreground">{iniciais(nomeCompleto)}</div>
        <div className="min-w-0 leading-tight">
          <strong className="block truncate text-sm">{nomeCompleto}</strong>
          <p className="text-xs text-muted-foreground">{ROTULO_PERFIL[perfil]}</p>
        </div>
      </NavLink>
    </>
  );
}

/** Estrutura das telas autenticadas: menu lateral, cabeçalho com o usuário e o conteúdo da rota. */
export function AppLayout() {
  const { sessao, perfilAtivo, sair } = useAuth();
  const [menuAberto, setMenuAberto] = useState(false);
  const funcionalidades = funcionalidadesDoPerfil(perfilAtivo);
  if (!sessao || !perfilAtivo) return null; // as rotas já garantem sessão e perfil

  const propsDoMenu = { nomeCompleto: sessao.usuario.nomeCompleto, perfil: perfilAtivo, funcionalidades };

  return (
    <div className="flex min-h-screen bg-background">
      <aside className="sticky top-0 hidden h-dvh w-64 shrink-0 flex-col self-start border-r border-border bg-sidebar px-4 py-5 lg:flex">
        <ConteudoDoMenu {...propsDoMenu} />
      </aside>

      <DialogPrimitive.Root open={menuAberto} onOpenChange={setMenuAberto}>
        <DialogPrimitive.Portal>
          <DialogPrimitive.Overlay className="fixed inset-0 z-50 bg-black/40 lg:hidden" />
          <DialogPrimitive.Content
            aria-describedby={undefined}
            className="fixed inset-y-0 left-0 z-50 flex w-72 max-w-[calc(100%-3rem)] flex-col border-r border-border bg-sidebar px-4 py-5 shadow-lg lg:hidden"
          >
            <DialogPrimitive.Title className="sr-only">Menu</DialogPrimitive.Title>
            <ConteudoDoMenu {...propsDoMenu} aoNavegar={() => setMenuAberto(false)} />
            <DialogPrimitive.Close className="absolute right-3 top-3 cursor-pointer rounded-sm opacity-70 transition-opacity hover:opacity-100">
              <X className="size-4" />
              <span className="sr-only">Fechar menu</span>
            </DialogPrimitive.Close>
          </DialogPrimitive.Content>
        </DialogPrimitive.Portal>
      </DialogPrimitive.Root>

      <div className="min-w-0 flex-1">
        <header className="flex min-h-16 items-center gap-2 border-b border-border bg-card px-4 py-3 sm:px-6">
          <Button variant="ghost" size="sm" aria-label="Abrir menu" onClick={() => setMenuAberto(true)} className="-ml-2 lg:hidden">
            <Menu />
          </Button>
          <Link to="/" className="flex items-center gap-2 text-sm font-medium lg:hidden"><Building2 size={18} />Condomínio</Link>
          <Link to={CAMINHO_MINHA_CONTA} className="ml-auto hidden text-sm text-muted-foreground hover:text-foreground hover:underline sm:inline">
            {sessao.usuario.nomeCompleto} · {ROTULO_PERFIL[perfilAtivo]}
          </Link>
          <Button variant="ghost" size="sm" onClick={sair} className="ml-auto sm:ml-0">
            <LogOut />Sair
          </Button>
        </header>
        <main className="mx-auto max-w-5xl px-4 py-6 sm:px-6 sm:py-8"><Outlet /></main>
      </div>
    </div>
  );
}
