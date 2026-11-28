import { BrowserRouter, Navigate, Route, Routes } from "react-router-dom";
import { AuthProvider } from "@/auth/AuthProvider";
import { AppLayout } from "@/components/layout/AppLayout";
import TelaInicio from "@/pages/TelaInicio";
import TelaGerenciarChamados from "@/pages/comunicacao/TelaGerenciarChamados";
import TelaManterComunicados from "@/pages/comunicacao/TelaManterComunicados";
import TelaManterEspacosDeLazer from "@/pages/espacos/TelaManterEspacosDeLazer";
import TelaGerenciarReservas from "@/pages/espacos/TelaGerenciarReservas";
import TelaSolicitarReserva from "@/pages/espacos/TelaSolicitarReserva";
import TelaManterUnidadesHabitacionais from "@/pages/espacos/TelaManterUnidadesHabitacionais";
import TelaManterCobrancas from "@/pages/financas/TelaManterCobrancas";
import TelaManterDespesas from "@/pages/financas/TelaManterDespesas";
import TelaIniciarSessao from "@/pages/identidade/TelaIniciarSessao";
import TelaManterEncomendas from "@/pages/portaria/TelaManterEncomendas";
import TelaManterVisitantes from "@/pages/portaria/TelaManterVisitantes";
import TelaMinhaConta from "@/pages/identidade/TelaMinhaConta";
import TelaManterUsuarios from "@/pages/identidade/TelaManterUsuarios";
import TelaGerenciarVinculosAUnidade from "@/pages/identidade/TelaGerenciarVinculosAUnidade";
import { CAMINHO_MINHA_CONTA, FUNCIONALIDADES } from "@/routes/funcionalidades";
import { PermitidoPara, RequerPerfilAtivo, RequerSessao } from "@/routes/RotasProtegidas";

/** Rotas da aplicação. Telas de funcionalidade ficam dentro do layout e checam o perfil. */
export function Rotas() {
  const { reservas, solicitarReserva, espacos, unidades, comunicados, chamados, visitantes, encomendas, despesas, cobrancas, usuarios, vinculos } = FUNCIONALIDADES;
  return (
    <Routes>
      <Route path="/login" element={<TelaIniciarSessao />} />

      <Route element={<RequerSessao />}>
        <Route element={<RequerPerfilAtivo />}>
          <Route element={<AppLayout />}>
            <Route path="/" element={<TelaInicio />} />
            <Route path={CAMINHO_MINHA_CONTA} element={<TelaMinhaConta />} />
            <Route path={reservas.caminho} element={<PermitidoPara perfis={reservas.perfis}><TelaGerenciarReservas /></PermitidoPara>} />
            <Route path={solicitarReserva.caminho} element={<PermitidoPara perfis={solicitarReserva.perfis}><TelaSolicitarReserva /></PermitidoPara>} />
            <Route path={espacos.caminho} element={<PermitidoPara perfis={espacos.perfis}><TelaManterEspacosDeLazer /></PermitidoPara>} />
            <Route path={unidades.caminho} element={<PermitidoPara perfis={unidades.perfis}><TelaManterUnidadesHabitacionais /></PermitidoPara>} />
            <Route path={comunicados.caminho} element={<PermitidoPara perfis={comunicados.perfis}><TelaManterComunicados /></PermitidoPara>} />
            <Route path={chamados.caminho} element={<PermitidoPara perfis={chamados.perfis}><TelaGerenciarChamados /></PermitidoPara>} />
            <Route path={visitantes.caminho} element={<PermitidoPara perfis={visitantes.perfis}><TelaManterVisitantes /></PermitidoPara>} />
            <Route path={encomendas.caminho} element={<PermitidoPara perfis={encomendas.perfis}><TelaManterEncomendas /></PermitidoPara>} />
            <Route path={usuarios.caminho} element={<PermitidoPara perfis={usuarios.perfis}><TelaManterUsuarios /></PermitidoPara>} />
            <Route path={vinculos.caminho} element={<PermitidoPara perfis={vinculos.perfis}><TelaGerenciarVinculosAUnidade /></PermitidoPara>} />
            <Route path={despesas.caminho} element={<PermitidoPara perfis={despesas.perfis}><TelaManterDespesas /></PermitidoPara>} />
            <Route path={cobrancas.caminho} element={<PermitidoPara perfis={cobrancas.perfis}><TelaManterCobrancas /></PermitidoPara>} />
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
