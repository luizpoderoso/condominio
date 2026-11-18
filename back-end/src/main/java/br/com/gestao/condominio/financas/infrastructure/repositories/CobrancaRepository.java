package br.com.gestao.condominio.financas.infrastructure.repositories;

import br.com.gestao.condominio.financas.domain.entities.Cobranca;
import br.com.gestao.condominio.financas.domain.enums.StatusCobranca;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import br.com.gestao.condominio.identidade.domain.entities.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository 
public interface CobrancaRepository extends JpaRepository<Cobranca, UUID>, JpaSpecificationExecutor<Cobranca> {

    boolean existsByUnidadeIdAndMesReferencia(UUID idUnidade, LocalDate mesReferencia);

    /** Cobranças não pagas das unidades às quais o usuário está vinculado (usado na inativação de conta). */
    @Query("SELECT DISTINCT COUNT(c.id) FROM Cobranca c " +
            "JOIN UnidadeHabitacional u ON c.unidade = u " +
            "JOIN VinculoHabitacional v ON u = v.unidade " +
            "WHERE c.status != 'PAGA' " +
            "AND v.usuario = :usuario")
    Integer contarCobrancasPendentesPorIdUsuario(@Param("usuario") Usuario usuario);

    /** cobranças pendentes da unidade já vencidas na data informada */
    boolean existsByUnidadeIdAndStatusAndDataVencimentoBefore(UUID idUnidade, StatusCobranca status, LocalDate data);

    /** busca com trava de escrita: duas notificações simultâneas do gateway não confirmam a mesma cobrança duas vezes */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cobranca c WHERE c.id = :id")
    Optional<Cobranca> buscarParaAtualizar(@Param("id") UUID id);

    @Override 
    @EntityGraph(attributePaths = {"unidade"})
    Page<Cobranca> findAll(Specification<Cobranca> spec, Pageable pageable);

    @Override 
    @EntityGraph(attributePaths = {"unidade"})
    Optional<Cobranca> findById(UUID id);
}