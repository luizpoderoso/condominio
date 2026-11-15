package br.com.gestao.condominio.portaria.infrastructure.repositories;

import br.com.gestao.condominio.portaria.domain.entities.Visita;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface VisitaRepository extends JpaRepository<Visita, UUID> {
}
