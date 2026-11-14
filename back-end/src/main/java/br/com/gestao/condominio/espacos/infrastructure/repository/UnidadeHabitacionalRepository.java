package br.com.gestao.condominio.espacos.infrastructure.repository;

import br.com.gestao.condominio.espacos.domain.entities.UnidadeHabitacional;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import br.com.gestao.condominio.identidade.domain.enums.StatusUsuario;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Query;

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

    List<UnidadeHabitacional> findAll(Specification<UnidadeHabitacional> spec, Sort sort);


    /*
    * Tem problema em usar @Query? No plano de projeto tá findAtivasEOcupadas
    */
    // Lista o número de unidades habitacionais que estão ativas e ocupadas
    @Query("""
    SELECT DISTINCT u
    FROM UnidadeHabitacional u
    JOIN u.vinculos v
    JOIN v.usuario usr
    WHERE u.statusAtividade = :statusAtividade
    AND usr.status = :statusUsuario
    """)
    List<UnidadeHabitacional>  findAtivasEOcupadas(
        @Param("statusAtividade") StatusAtividade statusAtividade,
        @Param("statusUsuario") StatusUsuario statusUsuario
    );

    // Conta o número de unidades habitacionais que estão ativas e ocupadas
    @Query("""
    SELECT COUNT(DISTINCT u)
    FROM UnidadeHabitacional u
    JOIN u.vinculos v
    JOIN v.usuario usr
    WHERE u.statusAtividade = :statusAtividade
    AND usr.status = :statusUsuario
    """)
    int  countAtivasEOcupadas(
        @Param("statusAtividade") StatusAtividade statusAtividade,
        @Param("statusUsuario") StatusUsuario statusUsuario
    );

}
