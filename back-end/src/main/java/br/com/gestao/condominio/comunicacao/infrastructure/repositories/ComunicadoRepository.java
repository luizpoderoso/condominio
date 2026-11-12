package br.com.gestao.condominio.comunicacao.infrastructure.repositories;

import br.com.gestao.condominio.comunicacao.domain.entities.Comunicado;
import br.com.gestao.condominio.comunicacao.domain.enums.StatusComunicado;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;
import java.util.UUID;

public interface ComunicadoRepository extends JpaRepository<Comunicado, UUID>, JpaSpecificationExecutor<Comunicado> {

    @Override
    @EntityGraph(attributePaths = "emissor")
    Page<Comunicado> findAll(Specification<Comunicado> spec, Pageable pageable);

    Optional<Comunicado> findByIdAndStatus(UUID id, StatusComunicado status);
}
