package br.com.gestao.condominio.core.interfaces;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;

import java.util.UUID;

public interface IEspacosIntegrationService {
    UnidadeHabitacional buscarUnidadePorId(UUID idUnidade);
}
