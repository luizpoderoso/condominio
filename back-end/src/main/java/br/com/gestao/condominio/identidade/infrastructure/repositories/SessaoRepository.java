package br.com.gestao.condominio.identidade.infrastructure.repositories;

import br.com.gestao.condominio.identidade.domain.entities.Sessao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SessaoRepository extends JpaRepository<Sessao, UUID> {
    @Modifying
    @Query("UPDATE Sessao s SET s.dataRevogacao = :agora " +
            "WHERE s.idUsuario = :idUsuario " +
            "AND s.dataRevogacao IS NULL " +
            "AND s.dataExpiracao > :agora")
    void revogarSessoesAtivasDoUsuario(@Param("idUsuario") UUID idUsuario, @Param("agora") Instant agora);
}
