package br.com.gestao.condominio.espacos.infrastructure.repositories;

import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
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

    // Listagem de Manter Espaços de Lazer. Os turnos não entram no EntityGraph: buscar uma coleção junto
    // com a paginação faria o Hibernate paginar em memória. Eles são carregados em lote (@BatchSize em EspacoDeLazer)
    Page<EspacoDeLazer> findAll(Specification<EspacoDeLazer> spec, Pageable pageable);

    // Unicidade do nome, sem diferenciar maiúsculas de minúsculas (no cadastro e na edição)
    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, UUID id);
}
