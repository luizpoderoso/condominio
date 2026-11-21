package br.com.gestao.condominio.core.interfaces;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;

public interface IFinancasIntegrationService {
    boolean usuarioPossuiPendenciasFinanceiras(Usuario usuario);
}
