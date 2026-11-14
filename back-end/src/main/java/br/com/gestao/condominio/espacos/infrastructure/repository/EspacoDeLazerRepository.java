package br.com.gestao.condominio.espacos.infrastructure.repository;

import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EspacoDeLazerRepository extends JpaRepository<EspacoDeLazer, UUID>, JpaSpecificationExecutor<EspacoDeLazer> {

    // Carregamento de Espaços
    List<EspacoDeLazer> findByStatus(StatusAtividade status);

    Optional<EspacoDeLazer> findByIdAndStatus(UUID id, StatusAtividade status);

    // Listagem de Manter Espaços de Lazer: já traz os turnos de cada espaço na mesma consulta
    @EntityGraph(attributePaths = "turnos")
    List<EspacoDeLazer> findAll(Specification<EspacoDeLazer> spec, Sort sort);

    // Unicidade do nome, sem diferenciar maiúsculas de minúsculas (no cadastro e na edição)
    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);
}
