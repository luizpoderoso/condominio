package br.com.gestao.condominio.core.interfaces;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;

import java.util.UUID;

public interface IFinancasIntegrationService {
    boolean usuarioPossuiPendenciasFinanceiras(Usuario usuario);
}
