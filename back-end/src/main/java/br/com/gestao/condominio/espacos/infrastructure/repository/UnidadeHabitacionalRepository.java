package br.com.gestao.condominio.espacos.infrastructure.repository;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface UnidadeHabitacionalRepository extends JpaRepository<UnidadeHabitacional, UUID> {

    // Valida se o usuário tem vínculo com a unidade habitacional que está tentando reservar o espaço
    boolean existsByIdAndVinculos_Usuario_Id(UUID idUnidade, UUID idRequisitante);
}