package br.com.gestao.condominio.core.interfaces;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;

public interface FinancasIntegrationService {
    boolean usuarioPossuiPendenciasFinanceiras(Usuario usuario);
}
