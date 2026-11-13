package br.com.gestao.condominio.espacos.application.services;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;

import java.util.List;
import java.util.UUID;

public interface IEspacosIntegrationService {

    int contarUnidadesAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario);
    List<UnidadeHabitacional> buscarUnidadesAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario);
    boolean isUnidadeDoMorador(UUID idUnidade, UUID idRequisitante);
    
}
