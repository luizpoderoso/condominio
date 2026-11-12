package br.com.gestao.condominio.core.interfaces;

import br.com.gestao.condominio.identidade.domain.entities.Usuario;

import java.util.Set;
import java.util.UUID;

public interface IIdentidadeIntegrationService {
    Usuario buscarUsuarioPorId(UUID idUsuario);
    Set<UUID> buscarIdsUnidadesDoUsuario(UUID idUsuario);
}
