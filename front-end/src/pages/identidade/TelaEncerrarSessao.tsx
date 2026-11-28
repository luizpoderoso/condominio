import { LogOut } from "lucide-react";
import { useAuth } from "@/auth/AuthProvider";
import { Button } from "@/components/ui/button";

export function TelaEncerrarSessao({ className }: { className?: string }) {
  const { sair } = useAuth();
  return (
    <Button variant="ghost" size="sm" onClick={sair} className={className}>
      <LogOut />Sair
    </Button>
  );
}
