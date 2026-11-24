package br.com.gestao.condominio.espacos.infrastructure.repositories;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface UnidadeHabitacionalRepository extends JpaRepository<UnidadeHabitacional, UUID>, JpaSpecificationExecutor<UnidadeHabitacional> {

    // Valida se o usuário tem vínculo com a unidade habitacional que está tentando reservar o espaço
    boolean existsByIdAndVinculos_Usuario_Id(UUID idUnidade, UUID idRequisitante);

    // Unidades com o status informado às quais o usuário está vinculado
    List<UnidadeHabitacional> findByVinculos_Usuario_IdAndStatusAtividadeOrderByBlocoAscNomeAsc(UUID idUsuario, StatusAtividade status);

    // Unicidade de nome + bloco, sem diferenciar maiúsculas de minúsculas
    boolean existsByNomeIgnoreCaseAndBlocoIgnoreCase(String nome, String bloco);

    Page<UnidadeHabitacional> findAll(Specification<UnidadeHabitacional> spec, Pageable pageable);

    // Opções de unidade para os campos de escolha das outras telas: todas de uma vez, sem paginação
    List<UnidadeHabitacional> findAll(Specification<UnidadeHabitacional> spec, Sort sort);

    // Unidades com o status informado que têm ao menos um morador com o status informado, sem repetir a unidade
    List<UnidadeHabitacional> findDistinctByStatusAtividadeAndVinculos_Usuario_Status(StatusAtividade statusAtividade, StatusUsuario statusUsuario);

    // Quantidade de unidades distintas que atendem aos mesmos critérios
    long countDistinctByStatusAtividadeAndVinculos_Usuario_Status(StatusAtividade statusAtividade, StatusUsuario statusUsuario);

    // Lista as unidades habitacionais ativas e ocupadas
    default List<UnidadeHabitacional> findAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario) {
        return findDistinctByStatusAtividadeAndVinculos_Usuario_Status(statusAtividade, statusUsuario);
    }

    // Conta as unidades habitacionais ativas e ocupadas
    default int countAtivasEOcupadas(StatusAtividade statusAtividade, StatusUsuario statusUsuario) {
        return Math.toIntExact(countDistinctByStatusAtividadeAndVinculos_Usuario_Status(statusAtividade, statusUsuario));
    }
}
