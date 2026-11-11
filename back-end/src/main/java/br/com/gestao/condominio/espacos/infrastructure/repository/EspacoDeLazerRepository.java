package br.com.gestao.condominio.espacos.infrastructure.repository;

import br.com.gestao.condominio.espacos.domain.entities.EspacoDeLazer;
import br.com.gestao.condominio.espacos.domain.enums.StatusAtividade;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface EspacoDeLazerRepository extends JpaRepository<EspacoDeLazer, UUID> {

    // Carregamento de Espaços
    List<EspacoDeLazer> findByStatus(StatusAtividade status);

    Optional<EspacoDeLazer> findByIdAndStatus(UUID id, StatusAtividade status);
}