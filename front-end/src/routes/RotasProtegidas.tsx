import type { ReactNode } from "react";
import { Link, Navigate, Outlet, useLocation } from "react-router-dom";
import { ShieldAlert } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import type { Perfil } from "@/services/identidade/tipos";

/** Só deixa passar quem iniciou a sessão; os demais vão para o login (e voltam depois). */
export function RequerSessao() {
  const { sessao } = useAuth();
  const location = useLocation();
  if (!sessao) return <Navigate to="/login" replace state={{ destino: location.pathname }} />;
  return <Outlet />;
}

/** Exige que um perfil tenha sido escolhido; senão, manda para a seleção de perfil. */
export function RequerPerfilAtivo() {
  const { perfilAtivo } = useAuth();
  if (!perfilAtivo) return <Navigate to="/perfil" replace />;
  return <Outlet />;
}

/** RF12: mostra erro de permissão se o perfil ativo não pode acessar a tela. */
export function PermitidoPara({ perfis, children }: { perfis: Perfil[]; children: ReactNode }) {
  const { perfilAtivo } = useAuth();
  if (perfilAtivo && perfis.includes(perfilAtivo)) return <>{children}</>;
  return (
    <Alert variant="destructive">
      <ShieldAlert className="size-4" />
      <AlertTitle>Acesso não permitido</AlertTitle>
      <AlertDescription>
        Seu perfil atual não tem permissão para acessar esta funcionalidade.{" "}
        <Link to="/" className="font-medium underline">Voltar ao início</Link>
      </AlertDescription>
    </Alert>
  );
}
