package br.com.gestao.condominio.portaria.infrastructure.repositories;

import br.com.gestao.condominio.portaria.domain.entities.Encomenda;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface EncomendaRepositoy extends JpaRepository<Encomenda, UUID>, JpaSpecificationExecutor<Encomenda> {
}
