package br.com.gestao.condominio.comunicacao.infrastructure.repositories;

import br.com.gestao.condominio.comunicacao.domain.entities.Chamado;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface ChamadoRepository extends JpaRepository<Chamado, UUID>, JpaSpecificationExecutor<Chamado> {

    @Override
    @EntityGraph(attributePaths = "unidade")
    Page<Chamado> findAll(Specification<Chamado> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"unidade", "historico"})
    Optional<Chamado> findDetalheById(UUID id);

    @EntityGraph(attributePaths = {"unidade", "historico"})
    Optional<Chamado> findDetalheByIdAndUnidadeIdIn(UUID id, Collection<UUID> unidadeIds);
}
