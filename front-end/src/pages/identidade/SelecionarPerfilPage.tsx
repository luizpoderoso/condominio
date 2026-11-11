import { useLocation, useNavigate } from "react-router-dom";
import { Briefcase, Building, Home, LogOut, ShieldCheck, type LucideIcon } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { ROTULO_PERFIL, type Perfil } from "@/services/identidade/tipos";

const ICONE_PERFIL: Record<Perfil, LucideIcon> = {
  MORADOR: Home,
  PORTEIRO: Building,
  SINDICO: Briefcase,
  ADMINISTRADOR: ShieldCheck,
};

/** UC01 — escolha do perfil com que o usuário vai usar o sistema (só os papéis vinculados a ele). */
export default function SelecionarPerfilPage() {
  const { sessao, perfilAtivo, selecionarPerfil, sair } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const destino = (location.state as { destino?: string } | null)?.destino ?? "/";

  if (!sessao) return null; // a rota já é protegida por <RequerSessao>

  function escolher(perfil: Perfil) {
    selecionarPerfil(perfil);
    navigate(destino, { replace: true });
  }

  return (
    <main className="grid min-h-screen place-items-center bg-background px-4">
      <Card className="w-full max-w-md">
        <CardHeader>
          <CardTitle className="text-xl">Olá, {sessao.usuario.nomeCompleto.split(" ")[0]}!</CardTitle>
          <CardDescription>Com qual perfil você quer entrar?</CardDescription>
        </CardHeader>
        <CardContent className="space-y-3">
          {sessao.papeis.map((perfil) => {
            const Icone = ICONE_PERFIL[perfil];
            return (
              <button
                key={perfil}
                type="button"
                onClick={() => escolher(perfil)}
                className="flex w-full cursor-pointer items-center gap-3 rounded-lg border bg-card p-4 text-left transition-colors hover:border-primary hover:bg-accent"
              >
                <span className="grid size-10 place-items-center rounded-lg bg-secondary text-secondary-foreground"><Icone size={20} /></span>
                <span className="font-medium">{ROTULO_PERFIL[perfil]}</span>
                {perfil === perfilAtivo && <span className="ml-auto text-xs text-muted-foreground">atual</span>}
              </button>
            );
          })}
          <Button variant="ghost" className="w-full" onClick={sair}><LogOut />Sair</Button>
        </CardContent>
      </Card>
    </main>
  );
}
