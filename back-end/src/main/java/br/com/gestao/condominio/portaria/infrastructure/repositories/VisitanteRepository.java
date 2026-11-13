package br.com.gestao.condominio.portaria.infrastructure.repositories;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import br.com.gestao.condominio.portaria.domain.entities.Visitante;

public interface VisitanteRepository extends JpaRepository<Visitante, UUID>, JpaSpecificationExecutor<Visitante> {

}
