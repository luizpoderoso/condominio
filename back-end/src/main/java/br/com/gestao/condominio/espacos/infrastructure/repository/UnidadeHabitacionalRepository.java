package br.com.gestao.condominio.espacos.infrastructure.repository;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface UnidadeHabitacionalRepository extends JpaRepository<UnidadeHabitacional, UUID> {

    // Valida se o usuário tem vínculo com a unidade habitacional que está tentando reservar o espaço
    boolean existsByIdAndVinculos_Usuario_Id(UUID idUnidade, UUID idRequisitante);

    // Unidades com o status informado às quais o usuário está vinculado
    List<UnidadeHabitacional> findByVinculos_Usuario_IdAndStatusAtividadeOrderByBlocoAscNomeAsc(UUID idUsuario, StatusAtividade status);
}
