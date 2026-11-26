package br.com.gestao.condominio.portaria.infrastructure.repositories;

import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface EncomendaRepositoy extends JpaRepository<Encomenda, UUID>, JpaSpecificationExecutor<Encomenda> {

    @EntityGraph(attributePaths = "unidadeDestino")
    Page<Encomenda> findAll(Specification<Encomenda> spec, Pageable pageable);
}
