package br.com.gestao.condominio.financas.infrastructure.repository;

import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository 
public interface CobrancaRepository extends JpaRepository<Cobranca, UUID>, JpaSpecificationExecutor<Cobranca> {

    List<Cobranca> findAllByOrderByDataVencimentoDesc();

    boolean existsByUnidadeIdAndMesReferencia(UUID idUnidade, LocalDate mesReferencia);

    @Override 
    @EntityGraph(attributePaths = {"unidade"})
    List<Cobranca> findAll(Specification<Cobranca> spec, Sort sort);

    @Override 
    @EntityGraph(attributePaths = {"unidade"})
    Optional<Cobranca> findById(UUID id);
}