import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { AuthProvider } from "@/auth/AuthProvider";
import { AppLayout } from "@/components/layout/AppLayout";
import InicioPage from "@/pages/InicioPage";
import GerenciarChamadosPage from "@/pages/comunicacao/GerenciarChamadosPage";
import ManterComunicadosPage from "@/pages/comunicacao/ManterComunicadosPage";
import EspacosDeLazerPage from "@/pages/espacos/EspacosDeLazerPage";
import GerenciarReservasPage from "@/pages/espacos/GerenciarReservasPage";
import SolicitarReservaPage from "@/pages/espacos/SolicitarReservaPage";
import UnidadesHabitacionaisPage from "@/pages/espacos/UnidadesHabitacionaisPage";
import ManterCobrancasPage from "@/pages/financas/ManterCobrancasPage";
import ManterDespesasPage from "@/pages/financas/ManterDespesasPage";
import LoginPage from "@/pages/identidade/LoginPage";
import ManterEncomendasPage from "@/pages/portaria/ManterEncomendasPage";
import ManterVisitantesPage from "@/pages/portaria/ManterVisitantesPage";
import MinhaContaPage from "@/pages/identidade/MinhaContaPage";
import ManterUsuariosPage from "@/pages/identidade/ManterUsuariosPage";
import VinculosHabitacionaisPage from "@/pages/identidade/VinculosHabitacionaisPage";
import { CAMINHO_MINHA_CONTA, FUNCIONALIDADES } from "@/routes/funcionalidades";
import { PermitidoPara, RequerPerfilAtivo, RequerSessao } from "@/routes/RotasProtegidas";

/** Rotas da aplicação. Telas de funcionalidade ficam dentro do layout e checam o perfil (RF12). */
export function Rotas() {
  const { reservas, solicitarReserva, espacos, unidades, comunicados, chamados, visitantes, encomendas, despesas, cobrancas, usuarios, vinculos } = FUNCIONALIDADES;
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />

      <Route element={<RequerSessao />}>
        <Route element={<RequerPerfilAtivo />}>
          <Route element={<AppLayout />}>
            <Route path="/" element={<InicioPage />} />
            <Route path={CAMINHO_MINHA_CONTA} element={<MinhaContaPage />} />
            <Route path={reservas.caminho} element={<PermitidoPara perfis={reservas.perfis}><GerenciarReservasPage /></PermitidoPara>} />
            <Route path={solicitarReserva.caminho} element={<PermitidoPara perfis={solicitarReserva.perfis}><SolicitarReservaPage /></PermitidoPara>} />
            <Route path={espacos.caminho} element={<PermitidoPara perfis={espacos.perfis}><EspacosDeLazerPage /></PermitidoPara>} />
            <Route path={unidades.caminho} element={<PermitidoPara perfis={unidades.perfis}><UnidadesHabitacionaisPage /></PermitidoPara>} />
            <Route path={comunicados.caminho} element={<PermitidoPara perfis={comunicados.perfis}><ManterComunicadosPage /></PermitidoPara>} />
            <Route path={chamados.caminho} element={<PermitidoPara perfis={chamados.perfis}><GerenciarChamadosPage /></PermitidoPara>} />
            <Route path={visitantes.caminho} element={<PermitidoPara perfis={visitantes.perfis}><ManterVisitantesPage /></PermitidoPara>} />
            <Route path={encomendas.caminho} element={<PermitidoPara perfis={encomendas.perfis}><ManterEncomendasPage /></PermitidoPara>} />
            <Route path={usuarios.caminho} element={<PermitidoPara perfis={usuarios.perfis}><ManterUsuariosPage /></PermitidoPara>} />
            <Route path={vinculos.caminho} element={<PermitidoPara perfis={vinculos.perfis}><VinculosHabitacionaisPage /></PermitidoPara>} />
            <Route path={despesas.caminho} element={<PermitidoPara perfis={despesas.perfis}><ManterDespesasPage /></PermitidoPara>} />
            <Route path={cobrancas.caminho} element={<PermitidoPara perfis={cobrancas.perfis}><ManterCobrancasPage /></PermitidoPara>} />
          </Route>
        </Route>
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
        <Rotas />
      </BrowserRouter>
    </AuthProvider>
  );
}
